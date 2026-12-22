package com.futboltv.espn.data.update

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.futboltv.espn.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class AppUpdateManager private constructor(
    private val appContext: Context,
    private val okHttpClient: OkHttpClient = defaultHttpClient()
) {

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val checkMutex = Mutex()
    private val downloadMutex = Mutex()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val directOkHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .proxy(Proxy.NO_PROXY)
            .build()
    }

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private fun loadInitialState(): AppUpdateState {
        val savedToken = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty()
        val cachedApk = File(getUpdatesDir(), UPDATE_APK_NAME).takeIf { it.exists() && it.length() > 0L }
        return AppUpdateState(
            repo = BuildConfig.GITHUB_REPO,
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentCommitSha = BuildConfig.GIT_COMMIT_SHA,
            autoUpdateEnabled = prefs.getBoolean(KEY_AUTO_UPDATE, true),
            hasTokenConfigured = savedToken.isNotBlank(),
            downloadedApkPath = cachedApk?.absolutePath,
            lastCheckedAtMillis = prefs.getLong(KEY_LAST_CHECKED_AT, 0L)
        )
    }

    private fun getUpdatesDir(): File {
        return File(appContext.cacheDir, "updates").apply { mkdirs() }
    }

    private fun executeWithProxyFallback(clientToUse: OkHttpClient = okHttpClient, request: Request): Response {
        return try {
            clientToUse.newCall(request).execute()
        } catch (e: IOException) {
            val uri = request.url.toUri()
            val hasConfiguredProxy = runCatching {
                ProxySelector.getDefault()?.select(uri)?.any { it.type() != Proxy.Type.DIRECT } == true
            }.getOrDefault(false) ||
                !System.getProperty("http.proxyHost").isNullOrBlank() ||
                !System.getProperty("https.proxyHost").isNullOrBlank()

            val causes = generateSequence<Throwable>(e) { it.cause }.toList()
            val hasConnectOrTimeout = causes.any { it is ConnectException || it is SocketTimeoutException }
            val combinedMsg = causes.mapNotNull { it.message }.joinToString(" ")
            val connectedToDifferentHost = hasConnectOrTimeout &&
                combinedMsg.isNotBlank() &&
                !combinedMsg.contains(request.url.host, ignoreCase = true)

            if (clientToUse.proxy == null && (hasConfiguredProxy || connectedToDifferentHost || hasConnectOrTimeout)) {
                directOkHttpClient.newCall(request).execute()
            } else {
                throw e
            }
        }
    }

    private fun buildApiRequest(url: String, acceptHeader: String = "application/vnd.github+json"): Request {
        val token = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty().trim()
        return Request.Builder()
            .url(url)
            .header("Accept", acceptHeader)
            .header("User-Agent", "ESPN-FutbolTV-Updater")
            .apply {
                if (token.isNotBlank()) {
                    header("Authorization", "Bearer $token")
                }
            }
            .get()
            .build()
    }

    suspend fun checkAndAutoUpdateIfNeeded(force: Boolean = false): AppUpdateState {
        val current = _state.value
        val now = System.currentTimeMillis()
        if (!force && current.lastCheckedAtMillis > 0L && (now - current.lastCheckedAtMillis) < STARTUP_THROTTLE_MS) {
            return current
        }
        return checkForUpdates(autoDownloadAndInstall = current.autoUpdateEnabled)
    }

    suspend fun checkForUpdates(autoDownloadAndInstall: Boolean = false): AppUpdateState = withContext(Dispatchers.IO) {
        checkMutex.withLock {
            val repo = _state.value.repo.ifBlank { BuildConfig.GITHUB_REPO }
            _state.update {
                it.copy(
                    status = AppUpdateStatus.CHECKING,
                    statusMessage = "Buscando actualizaciones en GitHub ($repo)...",
                    errorMessage = null
                )
            }

            try {
                val releaseResult = fetchLatestRelease(repo)
                val latestCommit = fetchLatestCommit(repo)
                val now = System.currentTimeMillis()
                prefs.edit().putLong(KEY_LAST_CHECKED_AT, now).apply()

                if (releaseResult == null) {
                    val hasToken = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty().isNotBlank()
                    val msg = if (latestCommit != null) {
                        val sha = latestCommit.sha.take(7)
                        val title = latestCommit.commit?.message?.lineSequence()?.firstOrNull().orEmpty()
                        "Último cambio en GitHub ($sha: $title), pero aún no hay un Release con APK publicado."
                    } else if (!hasToken) {
                        "No se encontraron releases en $repo. Si el repositorio es privado, hazlo público o agrega un Token de GitHub."
                    } else {
                        "No se encontró ningún Release publicado en $repo todavía."
                    }

                    _state.update {
                        it.copy(
                            status = AppUpdateStatus.UP_TO_DATE,
                            updateAvailable = false,
                            latestCommitSha = latestCommit?.sha?.take(7),
                            latestCommitMessage = latestCommit?.commit?.message?.lineSequence()?.firstOrNull(),
                            lastCheckedAtMillis = now,
                            statusMessage = msg,
                            errorMessage = null
                        )
                    }
                    return@withLock _state.value
                }

                val apkAsset = releaseResult.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                }
                val versionJsonAsset = releaseResult.assets.firstOrNull {
                    it.name.equals("version.json", ignoreCase = true)
                }
                val remoteVersionJson = versionJsonAsset?.let { fetchRemoteVersionJson(it) }

                val remoteVersionCode = remoteVersionJson?.versionCode?.takeIf { it > 0 }
                    ?: parseVersionCode(releaseResult.tagName, releaseResult.body)
                val remoteVersionName = remoteVersionJson?.versionName?.takeIf { it.isNotBlank() }
                    ?: releaseResult.tagName.trimStart('v', 'V').ifBlank {
                        releaseResult.name ?: "1.0"
                    }
                val remoteCommitSha = remoteVersionJson?.commitSha?.takeIf { it.isNotBlank() }
                    ?: latestCommit?.sha?.take(7)
                    ?: parseCommitShaFromBody(releaseResult.body)

                val isNewer = isRemoteUpdateNewer(
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentCommitSha = BuildConfig.GIT_COMMIT_SHA,
                    remoteVersionCode = remoteVersionCode,
                    remoteVersionName = remoteVersionName,
                    remoteCommitSha = remoteCommitSha
                )

                val cachedApkFile = File(getUpdatesDir(), UPDATE_APK_NAME)
                val downloadedReleaseId = prefs.getLong(KEY_DOWNLOADED_RELEASE_ID, -1L)
                val alreadyDownloaded = isNewer &&
                    apkAsset != null &&
                    downloadedReleaseId == releaseResult.id &&
                    cachedApkFile.exists() &&
                    cachedApkFile.length() == apkAsset.size

                if (isNewer && apkAsset != null) {
                    _state.update {
                        it.copy(
                            status = if (alreadyDownloaded) AppUpdateStatus.READY_TO_INSTALL else AppUpdateStatus.UPDATE_AVAILABLE,
                            updateAvailable = true,
                            latestVersionName = remoteVersionName,
                            latestVersionCode = remoteVersionCode,
                            latestTag = releaseResult.tagName,
                            latestCommitSha = remoteCommitSha,
                            latestCommitMessage = latestCommit?.commit?.message?.lineSequence()?.firstOrNull(),
                            releaseNotes = releaseResult.body?.trim(),
                            apkAssetName = apkAsset.name,
                            apkBrowserUrl = apkAsset.browserDownloadUrl,
                            apkApiUrl = apkAsset.apiUrl,
                            apkSizeBytes = apkAsset.size,
                            downloadedApkPath = if (alreadyDownloaded) cachedApkFile.absolutePath else null,
                            lastCheckedAtMillis = now,
                            statusMessage = if (alreadyDownloaded) {
                                "Actualización v$remoteVersionName descargada y lista para instalar"
                            } else {
                                "Nueva versión disponible: v$remoteVersionName"
                            },
                            errorMessage = null
                        )
                    }

                    if (autoDownloadAndInstall) {
                        if (alreadyDownloaded) {
                            installDownloadedApk()
                        } else {
                            downloadAndInstallUpdate(releaseResult.id)
                        }
                    }
                } else {
                    val upToDateMsg = if (isNewer && apkAsset == null) {
                        "Se detectó la versión v$remoteVersionName en GitHub, pero el Release no tiene archivo .apk adjunto."
                    } else {
                        "Tu app ya está en la última versión (v${BuildConfig.VERSION_NAME})"
                    }
                    _state.update {
                        it.copy(
                            status = AppUpdateStatus.UP_TO_DATE,
                            updateAvailable = false,
                            latestVersionName = remoteVersionName,
                            latestVersionCode = remoteVersionCode,
                            latestTag = releaseResult.tagName,
                            latestCommitSha = remoteCommitSha,
                            latestCommitMessage = latestCommit?.commit?.message?.lineSequence()?.firstOrNull(),
                            releaseNotes = releaseResult.body?.trim(),
                            lastCheckedAtMillis = now,
                            statusMessage = upToDateMsg,
                            errorMessage = null
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UnknownHostException) {
                _state.update {
                    it.copy(
                        status = AppUpdateStatus.ERROR,
                        statusMessage = null,
                        errorMessage = "Sin conexión o error DNS al consultar GitHub (${e.localizedMessage ?: "sin red"})"
                    )
                }
            } catch (_: SocketTimeoutException) {
                _state.update {
                    it.copy(
                        status = AppUpdateStatus.ERROR,
                        statusMessage = null,
                        errorMessage = "Tiempo de espera agotado al consultar actualizaciones en GitHub"
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        status = AppUpdateStatus.ERROR,
                        statusMessage = null,
                        errorMessage = e.localizedMessage ?: "Error al buscar actualizaciones"
                    )
                }
            }

            _state.value
        }
    }

    private fun fetchLatestRelease(repo: String): GitHubReleaseDto? {
        val latestReq = buildApiRequest("https://api.github.com/repos/$repo/releases/latest")
        executeWithProxyFallback(request = latestReq).use { response ->
            if (response.isSuccessful) {
                return json.decodeFromString<GitHubReleaseDto>(response.body.string())
            }
            if (response.code != 404) {
                throw IllegalStateException("Error consultando GitHub (HTTP ${response.code})")
            }
        }

        // Fallback: list releases (includes prereleases or releases if /latest returned 404)
        val listReq = buildApiRequest("https://api.github.com/repos/$repo/releases?per_page=1")
        executeWithProxyFallback(request = listReq).use { response ->
            if (response.isSuccessful) {
                val list = json.decodeFromString<List<GitHubReleaseDto>>(response.body.string())
                return list.firstOrNull { !it.draft }
            }
            return null
        }
    }

    private fun fetchLatestCommit(repo: String): GitHubCommitDto? {
        for (branch in listOf("master", "main")) {
            val req = buildApiRequest("https://api.github.com/repos/$repo/commits/$branch")
            runCatching {
                executeWithProxyFallback(request = req).use { response ->
                    if (response.isSuccessful) {
                        return json.decodeFromString<GitHubCommitDto>(response.body.string())
                    }
                }
            }
        }
        return null
    }

    private fun fetchRemoteVersionJson(asset: GitHubAssetDto): RemoteVersionJsonDto? {
        val hasToken = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty().isNotBlank()
        val url = if (hasToken && asset.apiUrl.isNotBlank()) asset.apiUrl else asset.browserDownloadUrl
        if (url.isBlank()) return null

        return runCatching {
            val req = if (hasToken && asset.apiUrl.isNotBlank()) {
                buildApiRequest(url, acceptHeader = "application/octet-stream")
            } else {
                Request.Builder().url(url).header("User-Agent", "ESPN-FutbolTV-Updater").get().build()
            }
            executeWithProxyFallback(request = req).use { response ->
                if (response.isSuccessful) {
                    json.decodeFromString<RemoteVersionJsonDto>(response.body.string())
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    suspend fun downloadAndInstallUpdate(releaseId: Long = 0L): Boolean = withContext(Dispatchers.IO) {
        downloadMutex.withLock {
            val current = _state.value
            val hasToken = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty().isNotBlank()
            val downloadUrl = if (hasToken && !current.apkApiUrl.isNullOrBlank()) {
                current.apkApiUrl
            } else {
                current.apkBrowserUrl
            }

            if (downloadUrl.isNullOrBlank()) {
                _state.update {
                    it.copy(
                        status = AppUpdateStatus.ERROR,
                        errorMessage = "No hay enlace de descarga de APK disponible"
                    )
                }
                return@withLock false
            }

            _state.update {
                it.copy(
                    status = AppUpdateStatus.DOWNLOADING,
                    downloadProgress = 0f,
                    statusMessage = "Descargando actualización v${current.latestVersionName ?: ""}...",
                    errorMessage = null
                )
            }

            val updatesDir = getUpdatesDir()
            val tempFile = File(updatesDir, "espn-update.tmp")
            val finalFile = File(updatesDir, UPDATE_APK_NAME)

            try {
                val request = if (hasToken && !current.apkApiUrl.isNullOrBlank()) {
                    buildApiRequest(downloadUrl, acceptHeader = "application/octet-stream")
                } else {
                    Request.Builder()
                        .url(downloadUrl)
                        .header("User-Agent", "ESPN-FutbolTV-Updater")
                        .get()
                        .build()
                }

                // Use a dedicated download client with longer read timeout
                val downloadClient = okHttpClient.newBuilder()
                    .readTimeout(120, TimeUnit.SECONDS)
                    .build()

                executeWithProxyFallback(clientToUse = downloadClient, request = request).use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Error descargando APK (HTTP ${response.code})")
                    }
                    val body = response.body
                    val totalBytes = body.contentLength().takeIf { it > 0L } ?: current.apkSizeBytes
                    var downloaded = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (totalBytes > 0L) {
                                    val progress = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                    _state.update { it.copy(downloadProgress = progress) }
                                }
                            }
                            output.flush()
                        }
                    }
                }

                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }

                if (releaseId > 0L) {
                    prefs.edit().putLong(KEY_DOWNLOADED_RELEASE_ID, releaseId).apply()
                }

                _state.update {
                    it.copy(
                        status = AppUpdateStatus.READY_TO_INSTALL,
                        downloadProgress = 1f,
                        downloadedApkPath = finalFile.absolutePath,
                        statusMessage = "Actualización lista. Abriendo instalador de Android...",
                        errorMessage = null
                    )
                }

                installDownloadedApk()
                true
            } catch (e: CancellationException) {
                tempFile.delete()
                throw e
            } catch (e: Exception) {
                tempFile.delete()
                _state.update {
                    it.copy(
                        status = AppUpdateStatus.ERROR,
                        downloadProgress = 0f,
                        statusMessage = null,
                        errorMessage = "Error descargando actualización: ${e.localizedMessage ?: "Error desconocido"}"
                    )
                }
                false
            }
        }
    }

    fun installDownloadedApk(): Boolean {
        val apkPath = _state.value.downloadedApkPath
            ?: File(getUpdatesDir(), UPDATE_APK_NAME).takeIf { it.exists() }?.absolutePath
        if (apkPath.isNullOrBlank()) return false

        val file = File(apkPath)
        if (!file.exists() || file.length() == 0L) return false

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !appContext.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(permIntent)
                _state.update {
                    it.copy(
                        status = AppUpdateStatus.READY_TO_INSTALL,
                        statusMessage = "Permite 'Instalar apps desconocidas' para ESPN y luego pulsa 'Instalar actualización'.",
                        errorMessage = null
                    )
                }
                return false
            }

            val apkUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            appContext.startActivity(installIntent)
            true
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    status = AppUpdateStatus.ERROR,
                    errorMessage = "No se pudo abrir el instalador: ${e.localizedMessage ?: "Error desconocido"}"
                )
            }
            false
        }
    }

    fun setAutoUpdateEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_UPDATE, enabled).apply()
        _state.update { it.copy(autoUpdateEnabled = enabled) }
    }

    fun setGitHubToken(token: String) {
        val clean = token.trim()
        if (clean.isBlank()) {
            prefs.edit().remove(KEY_GITHUB_TOKEN).apply()
        } else {
            prefs.edit().putString(KEY_GITHUB_TOKEN, clean).apply()
        }
        _state.update {
            it.copy(
                hasTokenConfigured = clean.isNotBlank(),
                statusMessage = if (clean.isNotBlank()) "Token de GitHub guardado" else "Token de GitHub eliminado",
                errorMessage = null
            )
        }
    }

    fun clearStatusMessages() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        private const val PREFS_NAME = "app_update_prefs"
        private const val KEY_AUTO_UPDATE = "auto_update_enabled"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_LAST_CHECKED_AT = "last_checked_at_millis"
        private const val KEY_DOWNLOADED_RELEASE_ID = "downloaded_release_id"
        private const val UPDATE_APK_NAME = "espn-update.apk"
        private const val STARTUP_THROTTLE_MS = 15 * 60_000L

        private val VERSION_CODE_BODY_REGEX = Regex("""versionCode\s*[:=]\s*(\d+)""", RegexOption.IGNORE_CASE)
        private val COMMIT_SHA_BODY_REGEX = Regex("""`([0-9a-fA-F]{7,40})`""")

        @Volatile
        private var INSTANCE: AppUpdateManager? = null

        fun getInstance(context: Context): AppUpdateManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppUpdateManager(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        internal fun parseVersionCode(tagName: String, body: String?): Int {
            val bodyMatch = body?.let { VERSION_CODE_BODY_REGEX.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
            if (bodyMatch != null && bodyMatch > 0) return bodyMatch

            val segments = tagName.trimStart('v', 'V').split('.').mapNotNull { it.toIntOrNull() }
            return if (segments.size >= 3) {
                segments.last() + 1
            } else {
                0
            }
        }

        internal fun parseCommitShaFromBody(body: String?): String? {
            return body?.let { COMMIT_SHA_BODY_REGEX.find(it)?.groupValues?.getOrNull(1)?.take(7) }
        }

        internal fun isRemoteUpdateNewer(
            currentVersionCode: Int,
            currentVersionName: String,
            currentCommitSha: String,
            remoteVersionCode: Int,
            remoteVersionName: String,
            remoteCommitSha: String?
        ): Boolean {
            if (remoteVersionCode > currentVersionCode) return true
            if (remoteVersionCode in 1 until currentVersionCode) return false

            val semverComparison = compareVersionNames(remoteVersionName, currentVersionName)
            if (semverComparison > 0) return true
            if (semverComparison < 0) return false

            if (!remoteCommitSha.isNullOrBlank() &&
                currentCommitSha.isNotBlank() &&
                currentCommitSha != "local" &&
                !remoteCommitSha.equals(currentCommitSha, ignoreCase = true)
            ) {
                return true
            }
            return false
        }

        internal fun compareVersionNames(remote: String, current: String): Int {
            val rParts = remote.trimStart('v', 'V').split('.', '-', '+').mapNotNull { it.toIntOrNull() }
            val cParts = current.trimStart('v', 'V').split('.', '-', '+').mapNotNull { it.toIntOrNull() }
            val maxLen = maxOf(rParts.size, cParts.size)
            for (i in 0 until maxLen) {
                val r = rParts.getOrElse(i) { 0 }
                val c = cParts.getOrElse(i) { 0 }
                if (r != c) return r.compareTo(c)
            }
            return 0
        }
    }
}
