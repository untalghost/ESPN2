package com.futboltv.espn.data.iptv.premium

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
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
import java.time.Instant
import java.util.concurrent.TimeUnit

@Serializable
data class GenerateTokenResponse(
    val ok: Boolean = false,
    val url: String? = null,
    val token: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("ttl_seconds") val ttlSeconds: Long? = null,
    val error: String? = null
)

@Serializable
data class CheckTokenResponse(
    val ok: Boolean = false,
    val url: String? = null,
    val token: String? = null,
    val reason: String? = null,
    @SerialName("needs_ad") val needsAd: Boolean = false,
    val renewed: Long? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("remaining_seconds") val remainingSeconds: Long? = null,
    val error: String? = null
)

class ListaPremiumClient(
    private val okHttpClient: OkHttpClient = defaultHttpClient(),
    private val baseUrl: String = BASE_URL
) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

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

    suspend fun generateToken(chatId: String = ""): Result<GenerateTokenResponse> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("$baseUrl/api/generar-token?chat_id=$chatId")
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept", "application/json")
                .header("Referer", "$baseUrl/")
                .get()
                .build()

            executeWithProxyFallback(request).use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Error del generador (HTTP ${response.code})")
                    )
                }
                val parsed = json.decodeFromString<GenerateTokenResponse>(body)
                if (!parsed.url.isNullOrBlank() && !parsed.token.isNullOrBlank()) {
                    Result.success(parsed)
                } else {
                    Result.failure(
                        IllegalStateException(parsed.error ?: "El servidor no devolvió un enlace M3U válido")
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            Result.failure(IllegalStateException("Sin conexión o error DNS al conectar con PlayList TV (${e.localizedMessage ?: "sin red"})", e))
        } catch (e: SocketTimeoutException) {
            Result.failure(IllegalStateException("Tiempo de espera agotado al conectar con PlayList TV", e))
        } catch (e: ConnectException) {
            Result.failure(IllegalStateException("No se pudo conectar con PlayList TV (${e.localizedMessage ?: "conexión rechazada"})", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkToken(token: String): Result<CheckTokenResponse> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("$baseUrl/api/check-token?token=$token")
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept", "application/json")
                .header("Referer", "$baseUrl/")
                .get()
                .build()

            executeWithProxyFallback(request).use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Error al verificar enlace (HTTP ${response.code})")
                    )
                }
                val parsed = json.decodeFromString<CheckTokenResponse>(body)
                Result.success(parsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val BASE_URL = "https://listapremium.myscreencol.workers.dev"
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        fun isPremiumWorkerUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            return url.trim().startsWith(BASE_URL, ignoreCase = true)
        }

        fun extractTokenFromUrl(url: String?): String? {
            if (url.isNullOrBlank()) return null
            return try {
                val query = URI(url.trim()).rawQuery ?: return null
                for (part in query.split("&")) {
                    val idx = part.indexOf('=')
                    if (idx > 0) {
                        val key = URLDecoder.decode(part.substring(0, idx), "UTF-8")
                        if (key == "token") {
                            return URLDecoder.decode(part.substring(idx + 1), "UTF-8").takeIf { it.isNotBlank() }
                        }
                    }
                }
                null
            } catch (_: Exception) {
                null
            }
        }

        fun parseExpiresAtMillis(
            expiresAtIso: String?,
            remainingSeconds: Long? = null,
            ttlSeconds: Long? = null,
            nowMillis: Long = System.currentTimeMillis()
        ): Long {
            if (!expiresAtIso.isNullOrBlank()) {
                runCatching {
                    return Instant.parse(expiresAtIso.trim()).toEpochMilli()
                }
            }
            val seconds = remainingSeconds ?: ttlSeconds
            if (seconds != null && seconds > 0L) {
                return nowMillis + (seconds * 1000L)
            }
            return 0L
        }
    }
}
