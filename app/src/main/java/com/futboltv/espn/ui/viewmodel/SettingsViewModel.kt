package com.futboltv.espn.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.futboltv.espn.data.iptv.premium.PremiumCheckOutcome
import com.futboltv.espn.data.iptv.premium.PremiumM3uAutoManager
import com.futboltv.espn.data.iptv.premium.PremiumM3uState
import com.futboltv.espn.data.model.Playlist
import com.futboltv.espn.data.model.ServerConfig
import com.futboltv.espn.data.repository.IPTVRepository
import com.futboltv.espn.data.update.AppUpdateManager
import com.futboltv.espn.data.update.AppUpdateState
import com.futboltv.espn.data.update.AppUpdateStatus
import com.futboltv.espn.data.utils.SeedDataHelper
import com.futboltv.espn.server.EmbeddedWebServer
import com.futboltv.espn.utils.NetworkUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isServerRunning: Boolean = false,
    val localIp: String = "127.0.0.1",
    val port: Int = 8080,
    val remoteUrl: String = "http://127.0.0.1:8080",
    val playlists: List<Playlist> = emptyList(),
    val serverConfig: ServerConfig = ServerConfig(),
    val channelCount: Int = 0,
    val matchCount: Int = 0,
    val isLoading: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val premiumState: PremiumM3uState = PremiumM3uState(),
    val appUpdateState: AppUpdateState = AppUpdateState()
)

class SettingsViewModel(
    private val context: Context,
    private val repository: IPTVRepository,
    private val webServer: EmbeddedWebServer
) : ViewModel() {

    private val premiumManager = PremiumM3uAutoManager.getInstance(context)
    private val appUpdateManager = AppUpdateManager.getInstance(context)
    private val _uiState = MutableStateFlow(
        SettingsUiState(
            isLoading = true,
            premiumState = premiumManager.state.value,
            appUpdateState = appUpdateManager.state.value
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadSettings()
        observePlaylists()
        observePremiumState()
        observeAppUpdateState()
    }

    private fun observePremiumState() {
        viewModelScope.launch {
            premiumManager.state.collect { pState ->
                _uiState.update { it.copy(premiumState = pState) }
            }
        }
    }

    private fun observeAppUpdateState() {
        viewModelScope.launch {
            appUpdateManager.state.collect { uState ->
                _uiState.update { it.copy(appUpdateState = uState) }
            }
        }
    }

    fun loadSettings() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val ip = NetworkUtils.getLocalIpAddress(context)
                val config = repository.getServerConfig()
                val port = config.port
                val isRunning = webServer.isRunning()
                val channelCount = repository.getChannelCount()
                val matches = repository.getAllMatchesFlow().first()

                _uiState.update {
                    it.copy(
                        isServerRunning = isRunning,
                        localIp = ip,
                        port = port,
                        remoteUrl = "http://$ip:$port",
                        serverConfig = config,
                        channelCount = channelCount,
                        matchCount = matches.size,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.localizedMessage) }
            }
        }
    }

    private fun observePlaylists() {
        viewModelScope.launch {
            repository.getAllPlaylistsFlow()
                .catch { e ->
                    _uiState.update { it.copy(error = e.localizedMessage) }
                }
                .collect { list ->
                    val channelCount = runCatching { repository.getChannelCount() }.getOrDefault(0)
                    _uiState.update {
                        it.copy(
                            playlists = list,
                            channelCount = channelCount
                        )
                    }
                }
        }
    }

    fun generateAndSyncPremiumM3u() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    message = "Generando enlace M3U y sincronizando...",
                    error = null
                )
            }
            val result = premiumManager.generateAndSync(repository)
            val channelCount = runCatching { repository.getChannelCount() }.getOrDefault(0)
            _uiState.update {
                if (result.success) {
                    it.copy(
                        isLoading = false,
                        channelCount = channelCount,
                        message = "¡Enlace M3U generado y sincronizado (${result.channelCount} canales)!",
                        error = null
                    )
                } else {
                    it.copy(
                        isLoading = false,
                        channelCount = channelCount,
                        message = null,
                        error = result.errorMessage ?: "No se pudo generar o sincronizar el enlace M3U"
                    )
                }
            }
        }
    }

    fun checkAndRenewPremiumM3u() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    message = "Verificando estado del enlace M3U...",
                    error = null
                )
            }
            val outcome = premiumManager.checkAndRenewIfNeeded(
                repository = repository,
                forceCheckServer = true,
                renewOnlyIfAutoEnabled = false
            )
            val channelCount = runCatching { repository.getChannelCount() }.getOrDefault(0)
            val pState = premiumManager.state.value
            _uiState.update {
                when (outcome) {
                    PremiumCheckOutcome.RENEWED -> it.copy(
                        isLoading = false,
                        channelCount = channelCount,
                        message = "¡El enlace había expirado! Se generó y sincronizó uno nuevo (${pState.channelCount} canales).",
                        error = null
                    )
                    PremiumCheckOutcome.STILL_VALID -> it.copy(
                        isLoading = false,
                        channelCount = channelCount,
                        message = "El enlace sigue activo (${PremiumM3uAutoManager.formatRemainingTime(pState.expiresAtMillis)} restantes).",
                        error = null
                    )
                    PremiumCheckOutcome.NO_LINK -> it.copy(
                        isLoading = false,
                        message = null,
                        error = "No hay ningún enlace generado todavía. Presiona 'Generar y Sincronizar'."
                    )
                    PremiumCheckOutcome.RENEW_FAILED, PremiumCheckOutcome.CHECK_ERROR -> it.copy(
                        isLoading = false,
                        message = null,
                        error = pState.errorMessage ?: "No se pudo verificar o renovar el enlace"
                    )
                    PremiumCheckOutcome.EXPIRED_AUTO_DISABLED -> it.copy(
                        isLoading = false,
                        message = "El enlace expiró y la auto-renovación está desactivada.",
                        error = null
                    )
                }
            }
        }
    }

    fun toggleAutoRenewPremiumM3u() {
        val next = !_uiState.value.premiumState.autoRenewEnabled
        premiumManager.setAutoRenewEnabled(next)
        _uiState.update {
            it.copy(
                message = if (next) {
                    "Auto-renovación activada: si el enlace expira se generará otro automáticamente"
                } else {
                    "Auto-renovación desactivada"
                },
                error = null
            )
        }
    }

    fun checkForAppUpdates() {
        viewModelScope.launch(Dispatchers.IO) {
            val state = appUpdateManager.checkForUpdates(autoDownloadAndInstall = false)
            _uiState.update {
                if (state.errorMessage != null) {
                    it.copy(error = state.errorMessage, message = null)
                } else {
                    it.copy(message = state.statusMessage, error = null)
                }
            }
        }
    }

    fun downloadOrInstallAppUpdate() {
        val current = appUpdateManager.state.value
        if (current.status == AppUpdateStatus.READY_TO_INSTALL && !current.downloadedApkPath.isNullOrBlank()) {
            appUpdateManager.installDownloadedApk()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = appUpdateManager.downloadAndInstallUpdate()
            val latest = appUpdateManager.state.value
            _uiState.update {
                if (ok) {
                    it.copy(message = latest.statusMessage, error = null)
                } else {
                    it.copy(error = latest.errorMessage ?: latest.statusMessage, message = null)
                }
            }
        }
    }

    fun toggleAutoUpdate() {
        val next = !_uiState.value.appUpdateState.autoUpdateEnabled
        appUpdateManager.setAutoUpdateEnabled(next)
        _uiState.update {
            it.copy(
                message = if (next) {
                    "Actualización automática activada: se descargará al detectar cambios en GitHub"
                } else {
                    "Actualización automática desactivada"
                },
                error = null
            )
        }
    }

    fun saveGitHubUpdateToken(token: String) {
        appUpdateManager.setGitHubToken(token)
        viewModelScope.launch(Dispatchers.IO) {
            val state = appUpdateManager.checkForUpdates(autoDownloadAndInstall = false)
            _uiState.update {
                if (state.errorMessage != null) {
                    it.copy(error = state.errorMessage, message = null)
                } else {
                    it.copy(message = state.statusMessage, error = null)
                }
            }
        }
    }

    fun startServer() {
        viewModelScope.launch {
            webServer.startServer()
            val ip = NetworkUtils.getLocalIpAddress(context)
            val port = repository.getServerConfig().port
            _uiState.update {
                it.copy(
                    isServerRunning = true,
                    localIp = ip,
                    port = port,
                    remoteUrl = "http://$ip:$port",
                    message = "Servidor Web iniciado con éxito"
                )
            }
        }
    }

    fun stopServer() {
        viewModelScope.launch {
            webServer.stopServer()
            _uiState.update {
                it.copy(
                    isServerRunning = false,
                    message = "Servidor Web detenido"
                )
            }
        }
    }

    fun syncPlaylist(playlistId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, message = "Sincronizando lista...", error = null) }
            try {
                if (playlistId == PremiumM3uAutoManager.PREMIUM_PLAYLIST_ID) {
                    val outcome = premiumManager.checkAndRenewIfNeeded(
                        repository = repository,
                        forceCheckServer = true,
                        renewOnlyIfAutoEnabled = true
                    )
                    if (outcome == PremiumCheckOutcome.RENEWED) {
                        val channelCount = repository.getChannelCount()
                        val syncedCount = premiumManager.state.value.channelCount
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                channelCount = channelCount,
                                message = "¡Enlace expirado renovado automáticamente ($syncedCount canales cargados)!",
                                error = null
                            )
                        }
                        return@launch
                    } else if (outcome == PremiumCheckOutcome.RENEW_FAILED) {
                        val channelCount = repository.getChannelCount()
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                channelCount = channelCount,
                                message = null,
                                error = premiumManager.state.value.errorMessage ?: "No se pudo renovar el enlace expirado"
                            )
                        }
                        return@launch
                    }
                }

                val result = repository.syncPlaylist(playlistId)
                if (result.success) {
                    SeedDataHelper.syncEventsToMatches(repository)
                }
                val channelCount = repository.getChannelCount()
                _uiState.update {
                    if (result.success) {
                        it.copy(
                            isLoading = false,
                            channelCount = channelCount,
                            message = "Lista sincronizada: ${result.channelCount} canales cargados",
                            error = null
                        )
                    } else {
                        it.copy(
                            isLoading = false,
                            channelCount = channelCount,
                            message = null,
                            error = result.errorMessage ?: "No se pudo sincronizar la lista"
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.localizedMessage) }
            }
        }
    }

    fun addXtreamPlaylist(
        name: String,
        serverUrl: String,
        username: String,
        password: String
    ) {
        if (serverUrl.isBlank() || username.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(error = "Por favor completa la URL del servidor, usuario y contraseña") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, message = "Conectando y sincronizando Xtream Codes...", error = null) }
            try {
                val playlist = repository.addXtreamPlaylist(
                    name = if (name.isBlank()) "Xtream IPTV" else name.trim(),
                    serverUrl = serverUrl.trim(),
                    username = username.trim(),
                    password = password.trim()
                )
                val syncErr = repository.syncStatus.value.errorMessage
                if (playlist.channelCount > 0) {
                    SeedDataHelper.syncEventsToMatches(repository)
                }
                val channelCount = repository.getChannelCount()
                _uiState.update {
                    if (syncErr != null && playlist.channelCount == 0) {
                        it.copy(
                            isLoading = false,
                            channelCount = channelCount,
                            message = null,
                            error = syncErr
                        )
                    } else {
                        it.copy(
                            isLoading = false,
                            channelCount = channelCount,
                            message = "¡Cuenta Xtream agregada (${playlist.channelCount} canales)!"
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Error al conectar con Xtream: ${e.localizedMessage ?: "Error desconocido"}"
                    )
                }
            }
        }
    }

    fun addM3uPlaylist(
        name: String,
        url: String
    ) {
        if (url.isBlank()) {
            _uiState.update { it.copy(error = "Por favor ingresa la URL de la lista M3U") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, message = "Descargando y procesando lista M3U...", error = null) }
            try {
                val playlist = repository.addM3uPlaylist(
                    name = if (name.isBlank()) "Lista M3U" else name.trim(),
                    url = url.trim(),
                    rawContent = null
                )
                val syncErr = repository.syncStatus.value.errorMessage
                if (playlist.channelCount > 0) {
                    SeedDataHelper.syncEventsToMatches(repository)
                }
                val channelCount = repository.getChannelCount()
                _uiState.update {
                    if (syncErr != null && playlist.channelCount == 0) {
                        it.copy(
                            isLoading = false,
                            channelCount = channelCount,
                            message = null,
                            error = syncErr
                        )
                    } else {
                        it.copy(
                            isLoading = false,
                            channelCount = channelCount,
                            message = "¡Lista M3U agregada (${playlist.channelCount} canales)!"
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Error al procesar lista M3U: ${e.localizedMessage ?: "Error desconocido"}"
                    )
                }
            }
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            try {
                repository.deletePlaylist(playlistId)
                _uiState.update { it.copy(message = "Lista eliminada") }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.localizedMessage) }
            }
        }
    }

    fun addCustomPluginUrl(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            try {
                repository.addCustomPluginUrl(url)
                val updatedConfig = repository.getServerConfig()
                _uiState.update {
                    it.copy(
                        serverConfig = updatedConfig,
                        message = "Plugin agregado correctamente"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.localizedMessage) }
            }
        }
    }

    fun removeCustomPluginUrl(url: String) {
        viewModelScope.launch {
            try {
                repository.removeCustomPluginUrl(url)
                val updatedConfig = repository.getServerConfig()
                _uiState.update { it.copy(serverConfig = updatedConfig) }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.localizedMessage) }
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null, error = null) }
    }

    class Factory(
        private val context: Context,
        private val repository: IPTVRepository,
        private val webServer: EmbeddedWebServer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(context, repository, webServer) as T
        }
    }
}
