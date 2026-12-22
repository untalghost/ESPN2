package com.futboltv.espn.data.iptv.premium

import android.content.Context
import android.content.SharedPreferences
import com.futboltv.espn.data.repository.IPTVRepository
import com.futboltv.espn.data.repository.SyncResult
import com.futboltv.espn.data.utils.SeedDataHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

data class PremiumM3uState(
    val currentUrl: String? = null,
    val token: String? = null,
    val expiresAtMillis: Long = 0L,
    val lastSyncedAtMillis: Long = 0L,
    val autoRenewEnabled: Boolean = true,
    val isGenerating: Boolean = false,
    val isChecking: Boolean = false,
    val channelCount: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

enum class PremiumCheckOutcome {
    NO_LINK,
    STILL_VALID,
    RENEWED,
    RENEW_FAILED,
    EXPIRED_AUTO_DISABLED,
    CHECK_ERROR
}

class PremiumM3uAutoManager private constructor(
    context: Context,
    private val client: ListaPremiumClient = ListaPremiumClient()
) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val generateMutex = Mutex()
    private val monitorStarted = AtomicBoolean(false)
    private val monitorScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val wakeChannel = Channel<Unit>(Channel.CONFLATED)

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<PremiumM3uState> = _state.asStateFlow()

    private fun loadInitialState(): PremiumM3uState {
        return PremiumM3uState(
            currentUrl = prefs.getString(KEY_URL, null),
            token = prefs.getString(KEY_TOKEN, null),
            expiresAtMillis = prefs.getLong(KEY_EXPIRES_AT, 0L),
            lastSyncedAtMillis = prefs.getLong(KEY_LAST_SYNCED_AT, 0L),
            autoRenewEnabled = prefs.getBoolean(KEY_AUTO_RENEW, true),
            channelCount = prefs.getInt(KEY_CHANNEL_COUNT, 0)
        )
    }

    private fun saveSession(
        token: String?,
        url: String?,
        expiresAtMillis: Long,
        lastSyncedAtMillis: Long,
        channelCount: Int
    ) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_URL, url)
            .putLong(KEY_EXPIRES_AT, expiresAtMillis)
            .putLong(KEY_LAST_SYNCED_AT, lastSyncedAtMillis)
            .putInt(KEY_CHANNEL_COUNT, channelCount)
            .apply()
    }

    fun startMonitor(repository: IPTVRepository) {
        if (!monitorStarted.compareAndSet(false, true)) return

        monitorScope.launch {
            try {
                // Ensure local metadata stays aligned with Room playlist if present
                val existingPlaylist = runCatching { repository.getPlaylistById(PREMIUM_PLAYLIST_ID) }.getOrNull()
                if (existingPlaylist != null) {
                    val savedToken = _state.value.token ?: ListaPremiumClient.extractTokenFromUrl(existingPlaylist.url)
                    if (savedToken != null && _state.value.token == null) {
                        saveSession(
                            token = savedToken,
                            url = existingPlaylist.url,
                            expiresAtMillis = _state.value.expiresAtMillis,
                            lastSyncedAtMillis = existingPlaylist.lastUpdated,
                            channelCount = existingPlaylist.channelCount
                        )
                        _state.update {
                            it.copy(
                                token = savedToken,
                                currentUrl = existingPlaylist.url,
                                lastSyncedAtMillis = existingPlaylist.lastUpdated,
                                channelCount = existingPlaylist.channelCount
                            )
                        }
                    } else if (_state.value.channelCount != existingPlaylist.channelCount) {
                        _state.update { it.copy(channelCount = existingPlaylist.channelCount) }
                    }
                }

                // Check immediately on startup; if no usable playlists exist, auto-generate one
                val allPlaylists = runCatching { repository.getAllPlaylists() }.getOrDefault(emptyList())
                val totalChannels = runCatching { repository.getChannelCount() }.getOrDefault(0)
                if (allPlaylists.isEmpty() || (totalChannels == 0 && allPlaylists.all { it.id == PREMIUM_PLAYLIST_ID })) {
                    generateAndSync(repository)
                } else {
                    checkAndRenewIfNeeded(
                        repository = repository,
                        forceCheckServer = true,
                        renewOnlyIfAutoEnabled = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep monitor alive even on startup errors
            }

            while (true) {
                val current = _state.value
                val delayMs = if (!current.token.isNullOrBlank() && current.autoRenewEnabled) {
                    if (current.expiresAtMillis > 0L) {
                        val untilExpiry = current.expiresAtMillis - System.currentTimeMillis()
                        if (untilExpiry <= EXPIRY_BUFFER_MS) {
                            5_000L
                        } else {
                            minOf(untilExpiry - EXPIRY_BUFFER_MS, PERIODIC_CHECK_INTERVAL_MS)
                                .coerceAtLeast(15_000L)
                        }
                    } else {
                        60_000L
                    }
                } else {
                    30_000L
                }

                withTimeoutOrNull(delayMs) {
                    wakeChannel.receive()
                }

                try {
                    val latest = _state.value
                    if (!latest.token.isNullOrBlank() && latest.autoRenewEnabled) {
                        checkAndRenewIfNeeded(
                            repository = repository,
                            forceCheckServer = true,
                            renewOnlyIfAutoEnabled = true
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Retry on next cycle
                }
            }
        }
    }

    suspend fun ensureAutoPlaylistIfEmpty(repository: IPTVRepository): SyncResult? {
        val playlists = runCatching { repository.getAllPlaylists() }.getOrDefault(emptyList())
        val totalChannels = runCatching { repository.getChannelCount() }.getOrDefault(0)
        if (playlists.isNotEmpty() && (totalChannels > 0 || playlists.any { it.id != PREMIUM_PLAYLIST_ID })) {
            return null
        }
        return generateAndSync(repository)
    }

    suspend fun generateAndSync(repository: IPTVRepository): SyncResult {
        return generateMutex.withLock {
            generateAndSyncLocked(repository)
        }
    }

    suspend fun checkAndRenewIfNeeded(
        repository: IPTVRepository,
        forceCheckServer: Boolean = true,
        renewOnlyIfAutoEnabled: Boolean = true
    ): PremiumCheckOutcome {
        return generateMutex.withLock {
            val current = _state.value
            val token = current.token
            if (token.isNullOrBlank()) {
                return@withLock PremiumCheckOutcome.NO_LINK
            }

            val shouldRenewLocally = current.expiresAtMillis > 0L &&
                System.currentTimeMillis() >= current.expiresAtMillis - EXPIRY_BUFFER_MS

            if (!forceCheckServer && !shouldRenewLocally) {
                return@withLock PremiumCheckOutcome.STILL_VALID
            }

            _state.update { it.copy(isChecking = true, errorMessage = null) }

            val checkResult = client.checkToken(token)
            if (checkResult.isSuccess) {
                val resp = checkResult.getOrThrow()
                val remaining = resp.remainingSeconds ?: 0L

                if (resp.ok && remaining > EXPIRY_BUFFER_SECONDS) {
                    val updatedExpiresAt = ListaPremiumClient.parseExpiresAtMillis(
                        expiresAtIso = resp.expiresAt,
                        remainingSeconds = resp.remainingSeconds
                    )
                    val activeUrl = resp.url?.takeIf { it.isNotBlank() } ?: current.currentUrl

                    // Ensure channels exist locally (e.g., if initial sync had failed offline)
                    val existingPlaylist = runCatching { repository.getPlaylistById(PREMIUM_PLAYLIST_ID) }.getOrNull()
                    var syncedCount = existingPlaylist?.channelCount ?: current.channelCount
                    var syncedAt = current.lastSyncedAtMillis
                    if (existingPlaylist == null || existingPlaylist.channelCount == 0) {
                        if (!activeUrl.isNullOrBlank()) {
                            val syncRes = repository.upsertAndSyncManagedM3uPlaylist(
                                playlistId = PREMIUM_PLAYLIST_ID,
                                name = PREMIUM_PLAYLIST_NAME,
                                url = activeUrl
                            )
                            if (syncRes.success) {
                                SeedDataHelper.syncEventsToMatches(repository)
                                syncedCount = syncRes.channelCount
                                syncedAt = System.currentTimeMillis()
                            }
                        }
                    }

                    saveSession(
                        token = token,
                        url = activeUrl,
                        expiresAtMillis = updatedExpiresAt,
                        lastSyncedAtMillis = syncedAt,
                        channelCount = syncedCount
                    )

                    _state.update {
                        it.copy(
                            isChecking = false,
                            currentUrl = activeUrl,
                            expiresAtMillis = updatedExpiresAt,
                            lastSyncedAtMillis = syncedAt,
                            channelCount = syncedCount,
                            statusMessage = "Enlace activo ($syncedCount canales)",
                            errorMessage = null
                        )
                    }
                    return@withLock PremiumCheckOutcome.STILL_VALID
                } else {
                    if (!renewOnlyIfAutoEnabled || current.autoRenewEnabled) {
                        _state.update {
                            it.copy(
                                isChecking = false,
                                statusMessage = "Enlace expirado, generando uno nuevo automáticamente..."
                            )
                        }
                        val renewResult = generateAndSyncLocked(repository)
                        return@withLock if (renewResult.success) {
                            PremiumCheckOutcome.RENEWED
                        } else {
                            PremiumCheckOutcome.RENEW_FAILED
                        }
                    } else {
                        _state.update {
                            it.copy(
                                isChecking = false,
                                expiresAtMillis = System.currentTimeMillis(),
                                statusMessage = "Enlace expirado (auto-renovación desactivada)"
                            )
                        }
                        return@withLock PremiumCheckOutcome.EXPIRED_AUTO_DISABLED
                    }
                }
            } else {
                val err = checkResult.exceptionOrNull()
                if (shouldRenewLocally && (!renewOnlyIfAutoEnabled || current.autoRenewEnabled)) {
                    _state.update {
                        it.copy(
                            isChecking = false,
                            statusMessage = "Renovando enlace expirado..."
                        )
                    }
                    val renewResult = generateAndSyncLocked(repository)
                    return@withLock if (renewResult.success) {
                        PremiumCheckOutcome.RENEWED
                    } else {
                        PremiumCheckOutcome.RENEW_FAILED
                    }
                }

                _state.update {
                    it.copy(
                        isChecking = false,
                        errorMessage = err?.localizedMessage ?: "No se pudo verificar el estado del enlace"
                    )
                }
                return@withLock PremiumCheckOutcome.CHECK_ERROR
            }
        }
    }

    private suspend fun generateAndSyncLocked(repository: IPTVRepository): SyncResult {
        _state.update {
            it.copy(
                isGenerating = true,
                isChecking = false,
                statusMessage = "Generando enlace M3U en PlayList TV...",
                errorMessage = null
            )
        }

        var tokenResult = client.generateToken()
        if (tokenResult.isFailure) {
            delay(600)
            tokenResult = client.generateToken()
        }
        if (tokenResult.isFailure) {
            val errMsg = tokenResult.exceptionOrNull()?.localizedMessage
                ?: "No se pudo generar el enlace M3U"
            _state.update {
                it.copy(
                    isGenerating = false,
                    statusMessage = null,
                    errorMessage = errMsg
                )
            }
            return SyncResult(success = false, errorMessage = errMsg)
        }

        val generated = tokenResult.getOrThrow()
        val url = generated.url.orEmpty()
        val token = generated.token.orEmpty()
        val initialExpiresAt = ListaPremiumClient.parseExpiresAtMillis(
            expiresAtIso = generated.expiresAt,
            ttlSeconds = generated.ttlSeconds
        )

        saveSession(
            token = token,
            url = url,
            expiresAtMillis = initialExpiresAt,
            lastSyncedAtMillis = _state.value.lastSyncedAtMillis,
            channelCount = _state.value.channelCount
        )

        _state.update {
            it.copy(
                currentUrl = url,
                token = token,
                expiresAtMillis = initialExpiresAt,
                statusMessage = "Enlace generado. Sincronizando canales automáticamente..."
            )
        }

        var syncResult = repository.upsertAndSyncManagedM3uPlaylist(
            playlistId = PREMIUM_PLAYLIST_ID,
            name = PREMIUM_PLAYLIST_NAME,
            url = url
        )

        if (!syncResult.success) {
            delay(600)
            syncResult = repository.upsertAndSyncManagedM3uPlaylist(
                playlistId = PREMIUM_PLAYLIST_ID,
                name = PREMIUM_PLAYLIST_NAME,
                url = url
            )
        }

        if (!syncResult.success) {
            val errMsg = syncResult.errorMessage ?: "Enlace generado, pero falló la sincronización"
            _state.update {
                it.copy(
                    isGenerating = false,
                    statusMessage = null,
                    errorMessage = errMsg
                )
            }
            wakeChannel.trySend(Unit)
            return syncResult
        }

        SeedDataHelper.syncEventsToMatches(repository)

        // Syncing lista.m3u activates the 72h TTL on the worker; query check-token to capture real expiration
        val activatedCheck = client.checkToken(token).getOrNull()
        val finalExpiresAt = if (activatedCheck != null && activatedCheck.ok) {
            ListaPremiumClient.parseExpiresAtMillis(
                expiresAtIso = activatedCheck.expiresAt,
                remainingSeconds = activatedCheck.remainingSeconds
            )
        } else {
            initialExpiresAt
        }

        val now = System.currentTimeMillis()
        saveSession(
            token = token,
            url = url,
            expiresAtMillis = finalExpiresAt,
            lastSyncedAtMillis = now,
            channelCount = syncResult.channelCount
        )

        _state.update {
            it.copy(
                isGenerating = false,
                isChecking = false,
                currentUrl = url,
                token = token,
                expiresAtMillis = finalExpiresAt,
                lastSyncedAtMillis = now,
                channelCount = syncResult.channelCount,
                statusMessage = "¡Enlace M3U generado y sincronizado (${syncResult.channelCount} canales)!",
                errorMessage = null
            )
        }

        wakeChannel.trySend(Unit)
        return syncResult
    }

    fun setAutoRenewEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_RENEW, enabled).apply()
        _state.update { it.copy(autoRenewEnabled = enabled) }
        wakeChannel.trySend(Unit)
    }

    fun onPlaylistDeleted(playlistId: String) {
        if (playlistId != PREMIUM_PLAYLIST_ID) return
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_URL)
            .remove(KEY_EXPIRES_AT)
            .remove(KEY_LAST_SYNCED_AT)
            .remove(KEY_CHANNEL_COUNT)
            .apply()
        _state.update {
            it.copy(
                currentUrl = null,
                token = null,
                expiresAtMillis = 0L,
                lastSyncedAtMillis = 0L,
                channelCount = 0,
                statusMessage = null,
                errorMessage = null
            )
        }
        wakeChannel.trySend(Unit)
    }

    fun clearStatusMessages() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        const val PREMIUM_PLAYLIST_ID = "listapremium_auto_playlist"
        const val PREMIUM_PLAYLIST_NAME = "Lista Premium TV (Auto)"

        private const val PREFS_NAME = "premium_m3u_prefs"
        private const val KEY_TOKEN = "token"
        private const val KEY_URL = "url"
        private const val KEY_EXPIRES_AT = "expires_at_millis"
        private const val KEY_LAST_SYNCED_AT = "last_synced_at_millis"
        private const val KEY_AUTO_RENEW = "auto_renew_enabled"
        private const val KEY_CHANNEL_COUNT = "channel_count"

        private const val EXPIRY_BUFFER_SECONDS = 30L
        private const val EXPIRY_BUFFER_MS = EXPIRY_BUFFER_SECONDS * 1000L
        private const val PERIODIC_CHECK_INTERVAL_MS = 5 * 60_000L

        @Volatile
        private var INSTANCE: PremiumM3uAutoManager? = null

        fun getInstance(context: Context): PremiumM3uAutoManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PremiumM3uAutoManager(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }

        fun formatRemainingTime(expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
            if (expiresAtMillis <= 0L) return "Sin expiración registrada"
            val diffSec = ((expiresAtMillis - nowMillis) / 1000L).coerceAtLeast(0L)
            if (diffSec == 0L) return "Expirado"
            val hours = diffSec / 3600L
            val minutes = (diffSec % 3600L) / 60L
            val seconds = diffSec % 60L
            return if (hours > 0) {
                "${hours}h ${minutes.toString().padStart(2, '0')}m ${seconds.toString().padStart(2, '0')}s"
            } else {
                "${minutes.toString().padStart(2, '0')}m ${seconds.toString().padStart(2, '0')}s"
            }
        }
    }
}
