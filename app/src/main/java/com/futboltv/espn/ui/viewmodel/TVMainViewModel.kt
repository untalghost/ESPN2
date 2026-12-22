package com.futboltv.espn.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.futboltv.espn.data.iptv.premium.PremiumM3uAutoManager
import com.futboltv.espn.data.iptv.premium.PremiumM3uState
import com.futboltv.espn.data.repository.IPTVRepository
import com.futboltv.espn.data.update.AppUpdateManager
import com.futboltv.espn.data.update.AppUpdateState
import com.futboltv.espn.data.utils.SeedDataHelper
import com.futboltv.espn.server.EmbeddedWebServer
import com.futboltv.espn.utils.NetworkUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TVSection(val title: String) {
    MATCHES("Partidos"),
    CHANNELS("Canales"),
    SETTINGS("Ajustes")
}

enum class SettingsTab(val title: String) {
    PLAYLISTS("Listas IPTV"),
    AUTO_M3U("PlayList TV"),
    SERVER("Servidor Web"),
    UPDATES("Actualizaciones")
}

data class TVMainUiState(
    val currentSection: TVSection = TVSection.MATCHES,
    val selectedSettingsTab: SettingsTab = SettingsTab.PLAYLISTS,
    val isServerRunning: Boolean = false,
    val localIp: String = "127.0.0.1",
    val port: Int = 8080,
    val remoteUrl: String = "http://127.0.0.1:8080",
    val isInitializing: Boolean = false,
    val isSyncing: Boolean = false,
    val syncError: String? = null,
    val syncMessage: String? = null,
    val syncedChannelCount: Int = 0,
    val premiumState: PremiumM3uState = PremiumM3uState(),
    val appUpdateState: AppUpdateState = AppUpdateState(),
    val isUpdateBannerDismissed: Boolean = false
)

class TVMainViewModel(
    private val context: Context,
    private val repository: IPTVRepository,
    private val webServer: EmbeddedWebServer
) : ViewModel() {

    private val premiumManager = PremiumM3uAutoManager.getInstance(context)
    private val appUpdateManager = AppUpdateManager.getInstance(context)
    private val _uiState = MutableStateFlow(
        TVMainUiState(
            premiumState = premiumManager.state.value,
            appUpdateState = appUpdateManager.state.value
        )
    )
    val uiState: StateFlow<TVMainUiState> = _uiState.asStateFlow()

    private var messageClearJob: Job? = null

    init {
        viewModelScope.launch {
            repository.syncStatus.collect { status ->
                _uiState.update {
                    it.copy(
                        isSyncing = status.isSyncing,
                        syncError = status.errorMessage,
                        syncedChannelCount = status.lastSyncedCount
                    )
                }
            }
        }

        viewModelScope.launch {
            var wasGenerating = false
            premiumManager.state.collect { pState ->
                _uiState.update { it.copy(premiumState = pState) }
                if (wasGenerating && !pState.isGenerating) {
                    if (pState.errorMessage == null && !pState.statusMessage.isNullOrBlank()) {
                        showTransientSyncMessage(pState.statusMessage)
                    } else if (pState.errorMessage != null) {
                        _uiState.update { it.copy(syncError = pState.errorMessage) }
                    }
                }
                wasGenerating = pState.isGenerating
            }
        }

        viewModelScope.launch {
            appUpdateManager.state.collect { uState ->
                _uiState.update { it.copy(appUpdateState = uState) }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            // Let first UI frame render smoothly before starting embedded Ktor server
            delay(150)
            webServer.startServer()
            delay(500)
            updateServerStatus()
        }

        viewModelScope.launch(Dispatchers.IO) {
            val result = SeedDataHelper.seedInitialDataIfEmpty(repository)
            if (!result.success && !result.errorMessage.isNullOrBlank()) {
                _uiState.update { it.copy(syncError = result.errorMessage, isSyncing = false) }
            }
            val autoResult = premiumManager.ensureAutoPlaylistIfEmpty(repository)
            if (autoResult != null) {
                if (autoResult.success) {
                    showTransientSyncMessage("¡Enlace M3U generado y sincronizado (${autoResult.channelCount} canales)!")
                } else if (!autoResult.errorMessage.isNullOrBlank()) {
                    _uiState.update { it.copy(syncError = autoResult.errorMessage, isSyncing = false) }
                }
            }
            premiumManager.startMonitor(repository)
        }

        viewModelScope.launch(Dispatchers.IO) {
            delay(2_000L)
            appUpdateManager.checkAndAutoUpdateIfNeeded(force = false)
        }
    }

    fun selectSection(section: TVSection) {
        _uiState.update { it.copy(currentSection = section) }
    }

    fun selectSettingsTab(tab: SettingsTab) {
        _uiState.update { it.copy(selectedSettingsTab = tab) }
    }

    fun openSettingsTab(tab: SettingsTab) {
        _uiState.update {
            it.copy(
                currentSection = TVSection.SETTINGS,
                selectedSettingsTab = tab
            )
        }
    }

    fun generateAndSyncPremiumM3u() {
        viewModelScope.launch(Dispatchers.IO) {
            messageClearJob?.cancel()
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    syncError = null,
                    syncMessage = "Generando enlace M3U en PlayList TV..."
                )
            }
            val result = premiumManager.generateAndSync(repository)
            if (result.success) {
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncError = null,
                        syncedChannelCount = result.channelCount
                    )
                }
                showTransientSyncMessage("¡Enlace M3U generado y sincronizado (${result.channelCount} canales)!")
            } else {
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncMessage = null,
                        syncError = result.errorMessage ?: "No se pudo generar el enlace M3U"
                    )
                }
            }
        }
    }

    fun onAppResumed() {
        updateServerStatus()
        viewModelScope.launch(Dispatchers.IO) {
            premiumManager.checkAndRenewIfNeeded(
                repository = repository,
                forceCheckServer = true,
                renewOnlyIfAutoEnabled = true
            )
            appUpdateManager.checkAndAutoUpdateIfNeeded(force = false)
        }
    }

    fun installOrDownloadUpdate() {
        val current = appUpdateManager.state.value
        if (!current.downloadedApkPath.isNullOrBlank()) {
            appUpdateManager.installDownloadedApk()
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                appUpdateManager.downloadAndInstallUpdate()
            }
        }
    }

    fun dismissUpdateBanner() {
        _uiState.update { it.copy(isUpdateBannerDismissed = true) }
    }

    private fun showTransientSyncMessage(msg: String) {
        messageClearJob?.cancel()
        _uiState.update { it.copy(syncMessage = msg, syncError = null) }
        messageClearJob = viewModelScope.launch {
            delay(5_000L)
            _uiState.update { it.copy(syncMessage = null) }
        }
    }

    fun dismissSyncMessage() {
        messageClearJob?.cancel()
        _uiState.update { it.copy(syncMessage = null) }
    }

    fun retrySync() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isSyncing = true, syncError = null) }
            val result = if (repository.getAllPlaylists().isEmpty()) {
                premiumManager.generateAndSync(repository)
            } else {
                SeedDataHelper.syncAllOrDefault(repository)
            }
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    syncError = if (result.success) null else result.errorMessage,
                    syncedChannelCount = result.channelCount
                )
            }
            if (result.success) {
                showTransientSyncMessage("Lista sincronizada (${result.channelCount} canales)")
            }
        }
    }

    fun dismissSyncError() {
        _uiState.update { it.copy(syncError = null) }
    }

    fun startServer() {
        webServer.startServer()
        updateServerStatus()
    }

    fun stopServer() {
        webServer.stopServer()
        updateServerStatus()
    }

    fun restartServer() {
        webServer.stopServer()
        webServer.startServer()
        updateServerStatus()
    }

    fun updateServerStatus() {
        val running = webServer.isRunning()
        val ip = NetworkUtils.getLocalIpAddress(context)
        val port = 8080
        val url = "http://$ip:$port"

        _uiState.update {
            it.copy(
                isServerRunning = running,
                localIp = ip,
                port = port,
                remoteUrl = url
            )
        }
    }

    class Factory(
        private val context: Context,
        private val repository: IPTVRepository,
        private val webServer: EmbeddedWebServer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TVMainViewModel(context, repository, webServer) as T
        }
    }
}
