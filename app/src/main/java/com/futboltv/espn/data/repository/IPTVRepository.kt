package com.futboltv.espn.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.futboltv.espn.data.iptv.ChannelCategoryHelper
import com.futboltv.espn.data.iptv.M3uParser
import com.futboltv.espn.data.iptv.premium.PremiumM3uAutoManager
import com.futboltv.espn.data.iptv.xtream.XtreamCodesClient
import com.futboltv.espn.data.local.AppDatabase
import com.futboltv.espn.data.local.entities.ChannelEntity
import com.futboltv.espn.data.local.entities.FootballMatchEntity
import com.futboltv.espn.data.local.entities.PlaylistEntity
import com.futboltv.espn.data.local.entities.ServerConfigEntity
import com.futboltv.espn.data.model.Channel
import com.futboltv.espn.data.model.FootballMatch
import com.futboltv.espn.data.model.Playlist
import com.futboltv.espn.data.model.PlaylistType
import com.futboltv.espn.data.model.ServerConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.ConnectException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLDecoder
import java.net.UnknownHostException
import java.nio.channels.UnresolvedAddressException
import java.util.UUID
import java.util.concurrent.TimeUnit

data class SyncResult(
    val success: Boolean,
    val channelCount: Int = 0,
    val errorMessage: String? = null
)

data class SyncStatus(
    val isSyncing: Boolean = false,
    val errorMessage: String? = null,
    val lastSyncedCount: Int = 0
)

class IPTVRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = AppDatabase.getInstance(appContext)
    private val playlistDao = db.playlistDao()
    private val channelDao = db.channelDao()
    private val footballMatchDao = db.footballMatchDao()
    private val serverConfigDao = db.serverConfigDao()

    private val xtreamClient = XtreamCodesClient()
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val directOkHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .proxy(Proxy.NO_PROXY)
            .build()
    }

    private fun executeWithProxyFallback(request: Request): Response {
        return try {
            okHttpClient.newCall(request).execute()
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

            if (okHttpClient.proxy == null && (hasConfiguredProxy || connectedToDifferentHost || hasConnectOrTimeout)) {
                directOkHttpClient.newCall(request).execute()
            } else {
                throw e
            }
        }
    }

    private val _syncStatus = MutableStateFlow(SyncStatus())
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    // ---------------- Playlists ----------------

    fun getAllPlaylistsFlow(): Flow<List<Playlist>> {
        return playlistDao.getAllPlaylistsFlow().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun getAllPlaylists(): List<Playlist> = withContext(Dispatchers.IO) {
        playlistDao.getAllPlaylists().map { it.toDomain() }
    }

    suspend fun getPlaylistById(playlistId: String): Playlist? = withContext(Dispatchers.IO) {
        playlistDao.getPlaylistById(playlistId)?.toDomain()
    }

    suspend fun upsertAndSyncManagedM3uPlaylist(
        playlistId: String,
        name: String,
        url: String
    ): SyncResult = withContext(Dispatchers.IO) {
        val existing = playlistDao.getPlaylistById(playlistId)?.toDomain()
        val now = System.currentTimeMillis()
        val playlist = Playlist(
            id = playlistId,
            name = name,
            type = PlaylistType.M3U,
            url = url,
            rawContent = null,
            createdAt = existing?.createdAt ?: now,
            lastUpdated = now,
            channelCount = existing?.channelCount ?: 0,
            isActive = true
        )
        playlistDao.insertOrUpdate(PlaylistEntity.fromDomain(playlist))
        syncPlaylist(playlistId)
    }

    suspend fun addM3uPlaylist(name: String, url: String? = null, rawContent: String? = null): Playlist = withContext(Dispatchers.IO) {
        val playlistId = UUID.randomUUID().toString()
        val safeRawContent = if (!url.isNullOrBlank()) null else rawContent
        val playlist = Playlist(
            id = playlistId,
            name = name,
            type = PlaylistType.M3U,
            url = url,
            rawContent = safeRawContent,
            createdAt = System.currentTimeMillis(),
            lastUpdated = System.currentTimeMillis(),
            channelCount = 0,
            isActive = true
        )
        playlistDao.insertOrUpdate(PlaylistEntity.fromDomain(playlist))

        // Parse channels immediately
        syncPlaylist(playlistId)
        playlistDao.getPlaylistById(playlistId)?.toDomain() ?: playlist
    }

    suspend fun addXtreamPlaylist(
        name: String,
        serverUrl: String,
        username: String,
        password: String
    ): Playlist = withContext(Dispatchers.IO) {
        val playlistId = UUID.randomUUID().toString()
        val playlist = Playlist(
            id = playlistId,
            name = name,
            type = PlaylistType.XTREAM,
            xtreamServerUrl = serverUrl,
            xtreamUsername = username,
            xtreamPassword = password,
            createdAt = System.currentTimeMillis(),
            lastUpdated = System.currentTimeMillis(),
            channelCount = 0,
            isActive = true
        )
        playlistDao.insertOrUpdate(PlaylistEntity.fromDomain(playlist))

        syncPlaylist(playlistId)
        playlistDao.getPlaylistById(playlistId)?.toDomain() ?: playlist
    }

    suspend fun addCustomServerPlaylist(name: String, serverUrl: String): Playlist = withContext(Dispatchers.IO) {
        val playlistId = UUID.randomUUID().toString()
        val playlist = Playlist(
            id = playlistId,
            name = name,
            type = PlaylistType.CUSTOM_SERVER,
            url = serverUrl,
            createdAt = System.currentTimeMillis(),
            lastUpdated = System.currentTimeMillis(),
            channelCount = 0,
            isActive = true
        )
        playlistDao.insertOrUpdate(PlaylistEntity.fromDomain(playlist))

        syncPlaylist(playlistId)
        playlistDao.getPlaylistById(playlistId)?.toDomain() ?: playlist
    }

    suspend fun syncPlaylist(playlistId: String): SyncResult = withContext(Dispatchers.IO) {
        val entity = playlistDao.getPlaylistById(playlistId)
            ?: return@withContext SyncResult(success = false, errorMessage = "Lista IPTV no encontrada")
        val playlist = entity.toDomain()

        _syncStatus.value = SyncStatus(isSyncing = true, errorMessage = null)

        var parsedChannels: List<Channel> = emptyList()
        var syncError: String? = null

        try {
            when (playlist.type) {
                PlaylistType.M3U, PlaylistType.CUSTOM_SERVER -> {
                    val raw = playlist.rawContent
                    if (!raw.isNullOrBlank()) {
                        parsedChannels = M3uParser.parse(raw, playlistId)
                    } else if (!playlist.url.isNullOrBlank()) {
                        val xtreamCreds = tryExtractXtreamFromM3uUrl(playlist.url)
                        if (xtreamCreds != null) {
                            parsedChannels = try {
                                xtreamClient.fetchAsChannels(
                                    playlistId = playlistId,
                                    serverUrl = xtreamCreds.first,
                                    username = xtreamCreds.second,
                                    password = xtreamCreds.third
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: UnknownHostException) {
                                throw e
                            } catch (e: UnresolvedAddressException) {
                                throw e
                            } catch (e: ConnectException) {
                                throw e
                            } catch (e: SocketTimeoutException) {
                                throw e
                            } catch (_: Exception) {
                                emptyList()
                            }
                        }
                        if (parsedChannels.isEmpty()) {
                            val req = Request.Builder()
                                .url(playlist.url)
                                .header("User-Agent", "IPTVSmartersPro")
                                .build()
                            executeWithProxyFallback(req).use { response ->
                                if (!response.isSuccessful) {
                                    syncError = "Error del servidor IPTV (HTTP ${response.code})"
                                } else {
                                    val stream = response.body.byteStream()
                                    parsedChannels = M3uParser.parseFromStream(stream, playlistId)
                                }
                            }
                        }
                    } else {
                        syncError = "La lista no tiene URL ni contenido"
                    }
                }
                PlaylistType.XTREAM -> {
                    if (!playlist.xtreamServerUrl.isNullOrBlank() &&
                        !playlist.xtreamUsername.isNullOrBlank() &&
                        !playlist.xtreamPassword.isNullOrBlank()
                    ) {
                        parsedChannels = xtreamClient.fetchAsChannels(
                            playlistId = playlistId,
                            serverUrl = playlist.xtreamServerUrl,
                            username = playlist.xtreamUsername,
                            password = playlist.xtreamPassword
                        )
                    } else {
                        syncError = "Credenciales Xtream incompletas"
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            val host = e.message?.substringAfter('"')?.substringBefore('"') ?: playlist.url ?: "servidor"
            syncError = "No se pudo encontrar el servidor '$host' (error de DNS). Verifica la URL o tu conexión."
        } catch (_: UnresolvedAddressException) {
            val host = playlist.url?.let { runCatching { URI(it).host }.getOrNull() }
                ?: playlist.xtreamServerUrl
                ?: "servidor"
            syncError = "No se pudo encontrar el servidor '$host' (error de DNS). Verifica la URL o tu conexión."
        } catch (_: SocketTimeoutException) {
            syncError = "Tiempo de espera agotado al conectar con el servidor IPTV."
        } catch (e: ConnectException) {
            syncError = "No se pudo conectar al servidor IPTV (${e.localizedMessage ?: "conexión rechazada"})."
        } catch (e: Exception) {
            syncError = "Error de sincronización: ${e.localizedMessage ?: "Error desconocido"}"
        }

        if (syncError != null) {
            _syncStatus.value = SyncStatus(
                isSyncing = false,
                errorMessage = syncError,
                lastSyncedCount = playlist.channelCount
            )
            return@withContext SyncResult(success = false, channelCount = playlist.channelCount, errorMessage = syncError)
        }

        if (parsedChannels.isEmpty()) {
            val msg = "La lista se descargó pero no contenía canales válidos."
            _syncStatus.value = SyncStatus(isSyncing = false, errorMessage = msg, lastSyncedCount = playlist.channelCount)
            return@withContext SyncResult(success = false, channelCount = playlist.channelCount, errorMessage = msg)
        }

        // Ensure only sports/football channels are persisted and cleanly categorized
        val sportsChannels = parsedChannels
            .filter { ChannelCategoryHelper.isSportsChannel(it.name, it.groupTitle) }
            .map { ch ->
                ch.copy(
                    isFootballChannel = ChannelCategoryHelper.isFootballChannel(ch.name, ch.groupTitle),
                    category = ChannelCategoryHelper.classifyNameAndGroup(ch.name, ch.groupTitle)
                )
            }

        if (sportsChannels.isEmpty()) {
            val msg = "La lista no contenía canales de deportes o fútbol válidos."
            _syncStatus.value = SyncStatus(isSyncing = false, errorMessage = msg, lastSyncedCount = playlist.channelCount)
            return@withContext SyncResult(success = false, channelCount = playlist.channelCount, errorMessage = msg)
        }

        // Preserve favorite status across resyncs and batch-insert safely
        val existingFavorites = channelDao.getFavoriteIdsByPlaylist(playlistId).toHashSet()
        val finalChannels = if (existingFavorites.isNotEmpty()) {
            sportsChannels.map { ch ->
                if (ch.id in existingFavorites) ch.copy(isFavorite = true) else ch
            }
        } else {
            sportsChannels
        }

        db.withTransaction {
            channelDao.deleteByPlaylistId(playlistId)
            val entities = finalChannels.map { ChannelEntity.fromDomain(it) }
            entities.chunked(500).forEach { batch ->
                channelDao.insertAll(batch)
            }

            // Update playlist metadata (avoid storing huge rawContent when URL is present)
            val updatedPlaylist = playlist.copy(
                rawContent = if (!playlist.url.isNullOrBlank()) null else playlist.rawContent,
                channelCount = finalChannels.size,
                lastUpdated = System.currentTimeMillis()
            )
            playlistDao.insertOrUpdate(PlaylistEntity.fromDomain(updatedPlaylist))
        }

        _syncStatus.value = SyncStatus(
            isSyncing = false,
            errorMessage = null,
            lastSyncedCount = finalChannels.size
        )
        return@withContext SyncResult(success = true, channelCount = finalChannels.size)
    }

    suspend fun deletePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        db.withTransaction {
            channelDao.deleteByPlaylistId(playlistId)
            playlistDao.deleteById(playlistId)
        }
        PremiumM3uAutoManager.getInstance(appContext).onPlaylistDeleted(playlistId)
    }

    // ---------------- Channels (Paged & Indexed, CursorWindow-Safe) ----------------

    fun getCategoryCountsFlow(): Flow<Map<String, Int>> {
        return channelDao.getCategoryCountsFlow().map { rows ->
            val map = LinkedHashMap<String, Int>(rows.size)
            for (row in rows) {
                map[row.category] = row.count
            }
            map
        }
    }

    fun getChannelCountFlow(): Flow<Int> = channelDao.getChannelCountFlow()

    fun getFavoriteCountFlow(): Flow<Int> = channelDao.getFavoriteCountFlow()

    suspend fun getChannelsForCategoryPaged(
        category: String,
        limit: Int,
        offset: Int,
        searchQuery: String = ""
    ): List<Channel> = withContext(Dispatchers.IO) {
        val cleanQuery = searchQuery.trim()
        val entities = if (cleanQuery.isBlank()) {
            when (category) {
                ChannelCategoryHelper.CATEGORY_ALL -> channelDao.getChannelsPaged(limit, offset)
                ChannelCategoryHelper.CATEGORY_FAVORITES -> channelDao.getFavoriteChannelsPaged(limit, offset)
                else -> channelDao.getChannelsByCategoryPaged(category, limit, offset)
            }
        } else {
            when (category) {
                ChannelCategoryHelper.CATEGORY_ALL -> channelDao.searchChannelsPaged(cleanQuery, limit, offset)
                ChannelCategoryHelper.CATEGORY_FAVORITES -> channelDao.searchFavoriteChannelsPaged(cleanQuery, limit, offset)
                else -> channelDao.searchChannelsByCategoryPaged(category, cleanQuery, limit, offset)
            }
        }
        entities.map { it.toDomain() }
    }

    suspend fun getChannelCountForCategory(
        category: String,
        searchQuery: String = ""
    ): Int = withContext(Dispatchers.IO) {
        val cleanQuery = searchQuery.trim()
        if (cleanQuery.isBlank()) {
            return@withContext when (category) {
                ChannelCategoryHelper.CATEGORY_ALL -> channelDao.getChannelCount()
                ChannelCategoryHelper.CATEGORY_FAVORITES -> channelDao.searchFavoriteChannelsCount("")
                else -> channelDao.searchChannelsByCategoryCount(category, "")
            }
        }
        when (category) {
            ChannelCategoryHelper.CATEGORY_ALL -> channelDao.searchChannelsCount(cleanQuery)
            ChannelCategoryHelper.CATEGORY_FAVORITES -> channelDao.searchFavoriteChannelsCount(cleanQuery)
            else -> channelDao.searchChannelsByCategoryCount(category, cleanQuery)
        }
    }

    suspend fun sanitizeExistingChannelsToSportsOnly() = withContext(Dispatchers.IO) {
        val outdatedCount = channelDao.countChannelsOutsideCategories(ChannelCategoryHelper.SPORTS_CATEGORIES)
        if (outdatedCount == 0) return@withContext

        val keptEntities = ArrayList<ChannelEntity>()
        val pageSize = 500
        var offset = 0
        while (true) {
            val batch = channelDao.getChannelsBatchRaw(pageSize, offset)
            if (batch.isEmpty()) break
            for (entity in batch) {
                if (ChannelCategoryHelper.isSportsChannel(entity.name, entity.groupTitle)) {
                    val newCategory = ChannelCategoryHelper.classifyNameAndGroup(entity.name, entity.groupTitle)
                    val isFootball = ChannelCategoryHelper.isFootballChannel(entity.name, entity.groupTitle)
                    keptEntities.add(
                        entity.copy(
                            category = newCategory,
                            isFootballChannel = isFootball
                        )
                    )
                }
            }
            if (batch.size < pageSize) break
            offset += pageSize
        }

        val countsByPlaylist = keptEntities.groupingBy { it.playlistId }.eachCount()
        val playlists = playlistDao.getAllPlaylists()

        db.withTransaction {
            channelDao.deleteAll()
            keptEntities.chunked(500).forEach { chunk ->
                channelDao.insertAll(chunk)
            }
            for (playlist in playlists) {
                val updatedCount = countsByPlaylist[playlist.id] ?: 0
                if (playlist.channelCount != updatedCount) {
                    playlistDao.insertOrUpdate(playlist.copy(channelCount = updatedCount))
                }
            }
        }
    }

    suspend fun getAllChannelsPaged(limit: Int = 500, offset: Int = 0): List<Channel> = withContext(Dispatchers.IO) {
        channelDao.getChannelsPaged(limit, offset).map { it.toDomain() }
    }

    suspend fun getChannelsByPlaylistPaged(
        playlistId: String,
        limit: Int = 500,
        offset: Int = 0
    ): List<Channel> = withContext(Dispatchers.IO) {
        channelDao.getChannelsByPlaylistPaged(playlistId, limit, offset).map { it.toDomain() }
    }

    fun getFavoriteChannelsFlow(): Flow<List<Channel>> {
        return channelDao.getFavoriteChannelsFlow().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getFootballChannelsFlow(): Flow<List<Channel>> {
        return channelDao.getFootballChannelsFlow().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getAllGroupsFlow(): Flow<List<String>> {
        return channelDao.getAllGroupsFlow()
    }

    suspend fun toggleChannelFavorite(channelId: String, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        channelDao.updateFavoriteStatus(channelId, isFavorite)
    }

    suspend fun deleteChannel(channelId: String) = withContext(Dispatchers.IO) {
        channelDao.deleteById(channelId)
    }

    suspend fun searchChannels(query: String): List<Channel> = withContext(Dispatchers.IO) {
        channelDao.searchChannels(query).map { it.toDomain() }
    }

    suspend fun getChannelCount(): Int = withContext(Dispatchers.IO) {
        channelDao.getChannelCount()
    }

    // ---------------- Football Matches ----------------

    fun getAllMatchesFlow(): Flow<List<FootballMatch>> {
        return footballMatchDao.getAllMatchesFlow().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun saveMatch(match: FootballMatch) = withContext(Dispatchers.IO) {
        footballMatchDao.insertOrUpdate(FootballMatchEntity.fromDomain(match))
    }

    suspend fun replaceAutoGeneratedMatches(matches: List<FootballMatch>) = withContext(Dispatchers.IO) {
        db.withTransaction {
            footballMatchDao.deleteAutoGeneratedMatches()
            if (matches.isNotEmpty()) {
                footballMatchDao.insertAll(matches.map { FootballMatchEntity.fromDomain(it) })
            }
        }
    }

    suspend fun deleteMatch(matchId: String) = withContext(Dispatchers.IO) {
        footballMatchDao.deleteById(matchId)
    }

    // ---------------- Server Config ----------------

    fun getServerConfigFlow(): Flow<ServerConfig> {
        return serverConfigDao.getConfigFlow().map { entity ->
            entity?.toDomain() ?: ServerConfig()
        }
    }

    suspend fun getServerConfig(): ServerConfig = withContext(Dispatchers.IO) {
        serverConfigDao.getConfig()?.toDomain() ?: ServerConfig()
    }

    suspend fun saveServerConfig(config: ServerConfig) = withContext(Dispatchers.IO) {
        serverConfigDao.insertOrUpdate(ServerConfigEntity.fromDomain(config))
    }

    suspend fun addCustomPluginUrl(url: String) = withContext(Dispatchers.IO) {
        val current = getServerConfig()
        if (!current.customPluginUrls.contains(url)) {
            val updated = current.copy(customPluginUrls = current.customPluginUrls + url)
            saveServerConfig(updated)
        }
    }

    suspend fun removeCustomPluginUrl(url: String) = withContext(Dispatchers.IO) {
        val current = getServerConfig()
        val updated = current.copy(customPluginUrls = current.customPluginUrls.filter { it != url })
        saveServerConfig(updated)
    }

    private fun tryExtractXtreamFromM3uUrl(url: String): Triple<String, String, String>? {
        return try {
            val uri = URI(url.trim())
            val scheme = uri.scheme?.lowercase() ?: return null
            if (scheme != "http" && scheme != "https") return null
            val host = uri.host ?: return null
            val path = uri.path ?: return null
            if (!path.endsWith("/get.php", ignoreCase = true)) return null

            val query = uri.rawQuery ?: return null
            val params = query.split("&").mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) {
                    null
                } else {
                    val key = URLDecoder.decode(part.substring(0, idx), "UTF-8")
                    val value = URLDecoder.decode(part.substring(idx + 1), "UTF-8")
                    key to value
                }
            }.toMap()

            val username = params["username"]?.trim().orEmpty()
            val password = params["password"]?.trim().orEmpty()
            if (username.isBlank() || password.isBlank()) return null

            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            val basePath = path.substringBeforeLast("/get.php", "")
            val baseUrl = "$scheme://$host$portPart$basePath"
            Triple(baseUrl, username, password)
        } catch (_: Exception) {
            null
        }
    }
}
