package com.futboltv.espn.ui.tv

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.futboltv.espn.data.update.AppUpdateState
import com.futboltv.espn.data.update.AppUpdateStatus
import com.futboltv.espn.ui.player.TVPlayerScreen
import com.futboltv.espn.ui.viewmodel.ChannelsViewModel
import com.futboltv.espn.ui.viewmodel.MatchViewModel
import com.futboltv.espn.ui.viewmodel.SettingsTab
import com.futboltv.espn.ui.viewmodel.SettingsViewModel
import com.futboltv.espn.ui.viewmodel.TVMainViewModel
import com.futboltv.espn.ui.viewmodel.TVPlayerViewModel
import com.futboltv.espn.ui.viewmodel.TVSection
import kotlinx.coroutines.delay

@Composable
fun TVScreen(
    mainViewModel: TVMainViewModel,
    matchViewModel: MatchViewModel,
    channelsViewModel: ChannelsViewModel,
    settingsViewModel: SettingsViewModel,
    playerViewModel: TVPlayerViewModel,
    modifier: Modifier = Modifier
) {
    val mainUiState by mainViewModel.uiState.collectAsState()
    var isPlayingFullScreen by remember { mutableStateOf(false) }
    val activeNavFocusRequester = remember { FocusRequester() }
    var hasMainContentFocus by remember { mutableStateOf(false) }
    val inputModeManager = LocalInputModeManager.current
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused

    if (mainUiState.isInitializing) {
        TVSplashScreen()
    } else {
        LaunchedEffect(isPlayingFullScreen, hasMainContentFocus, isWindowFocused, mainUiState.currentSection) {
            if (!isPlayingFullScreen && isWindowFocused && !hasMainContentFocus) {
                delay(120)
                if (!isPlayingFullScreen && !hasMainContentFocus) {
                    runCatching { activeNavFocusRequester.requestFocus() }
                }
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF0C1017))
                .onPreviewKeyEvent { event ->
                    if (!isPlayingFullScreen && event.type == KeyEventType.KeyDown) {
                        val code = event.nativeKeyEvent.keyCode
                        val isDpadNav = code == KeyEvent.KEYCODE_DPAD_UP ||
                            code == KeyEvent.KEYCODE_DPAD_DOWN ||
                            code == KeyEvent.KEYCODE_DPAD_LEFT ||
                            code == KeyEvent.KEYCODE_DPAD_RIGHT
                        val isDpadSelect = code == KeyEvent.KEYCODE_DPAD_CENTER ||
                            code == KeyEvent.KEYCODE_ENTER ||
                            code == KeyEvent.KEYCODE_NUMPAD_ENTER
                        if (isDpadNav || isDpadSelect) {
                            inputModeManager.requestInputMode(InputMode.Keyboard)
                            if (!hasMainContentFocus) {
                                runCatching { activeNavFocusRequester.requestFocus() }
                                if (isDpadNav) return@onPreviewKeyEvent true
                            }
                        }
                    }
                    false
                }
        ) {
            val uState = mainUiState.appUpdateState
            val hasUpdateAvailable = uState.updateAvailable ||
                uState.status == AppUpdateStatus.READY_TO_INSTALL ||
                uState.status == AppUpdateStatus.UPDATE_AVAILABLE

            val showUpdateBanner = !mainUiState.isUpdateBannerDismissed &&
                (uState.status == AppUpdateStatus.UPDATE_AVAILABLE ||
                    uState.status == AppUpdateStatus.DOWNLOADING ||
                    uState.status == AppUpdateStatus.READY_TO_INSTALL)

            val isBusy = mainUiState.isSyncing || mainUiState.premiumState.isGenerating
            val busyMessage = mainUiState.premiumState.statusMessage
                ?: mainUiState.syncMessage
                ?: "Sincronizando canales IPTV..."

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .onFocusChanged { hasMainContentFocus = it.hasFocus }
                    .focusProperties {
                        canFocus = !isPlayingFullScreen
                        onEnter = {
                            if (isPlayingFullScreen) {
                                cancelFocusChange()
                            }
                        }
                    }
                    .focusGroup()
            ) {
                val useSidebar = maxWidth >= 700.dp
                val sidebarWidth = if (maxWidth >= 960.dp) 216.dp else 184.dp

                val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
                    Column(modifier = contentModifier) {
                        if (isBusy || !mainUiState.syncError.isNullOrBlank() || !mainUiState.syncMessage.isNullOrBlank()) {
                            SyncStatusBanner(
                                isSyncing = isBusy,
                                busyMessage = busyMessage,
                                successMessage = mainUiState.syncMessage,
                                errorMessage = mainUiState.syncError,
                                onRetry = {
                                    mainViewModel.retrySync()
                                    runCatching { activeNavFocusRequester.requestFocus() }
                                },
                                onOpenSettings = {
                                    mainViewModel.openSettingsTab(SettingsTab.PLAYLISTS)
                                },
                                onDismiss = {
                                    mainViewModel.dismissSyncError()
                                    mainViewModel.dismissSyncMessage()
                                    runCatching { activeNavFocusRequester.requestFocus() }
                                }
                            )
                        }

                        if (showUpdateBanner) {
                            AppUpdateBanner(
                                updateState = uState,
                                onInstallOrDownload = { mainViewModel.installOrDownloadUpdate() },
                                onOpenSettings = {
                                    mainViewModel.openSettingsTab(SettingsTab.UPDATES)
                                },
                                onDismiss = {
                                    mainViewModel.dismissUpdateBanner()
                                    runCatching { activeNavFocusRequester.requestFocus() }
                                }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            when (mainUiState.currentSection) {
                                TVSection.MATCHES -> {
                                    MatchesScreen(
                                        viewModel = matchViewModel,
                                        isPlayerOpen = isPlayingFullScreen,
                                        fallbackFocusRequester = activeNavFocusRequester,
                                        onMatchClick = { match ->
                                            playerViewModel.playMatch(match)
                                            isPlayingFullScreen = true
                                        }
                                    )
                                }
                                TVSection.CHANNELS -> {
                                    ChannelsScreen(
                                        viewModel = channelsViewModel,
                                        isPlayerOpen = isPlayingFullScreen,
                                        fallbackFocusRequester = activeNavFocusRequester,
                                        onChannelClick = { channel ->
                                            playerViewModel.playChannel(channel)
                                            isPlayingFullScreen = true
                                        }
                                    )
                                }
                                TVSection.SETTINGS -> {
                                    SettingsScreen(
                                        viewModel = settingsViewModel,
                                        selectedTab = mainUiState.selectedSettingsTab,
                                        onSelectTab = { mainViewModel.selectSettingsTab(it) },
                                        fallbackFocusRequester = activeNavFocusRequester
                                    )
                                }
                            }
                        }
                    }
                }

                if (useSidebar) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        TVSidebar(
                            currentSection = mainUiState.currentSection,
                            onSelectSection = { mainViewModel.selectSection(it) },
                            isServerRunning = mainUiState.isServerRunning,
                            serverUrl = mainUiState.remoteUrl,
                            appVersionName = uState.currentVersionName,
                            hasUpdateAvailable = hasUpdateAvailable,
                            premiumState = mainUiState.premiumState,
                            onGenerateM3uClick = { mainViewModel.generateAndSyncPremiumM3u() },
                            activeNavFocusRequester = activeNavFocusRequester,
                            sidebarWidth = sidebarWidth
                        )
                        mainContent(
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        mainContent(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                        TVBottomBar(
                            currentSection = mainUiState.currentSection,
                            onSelectSection = { mainViewModel.selectSection(it) },
                            hasUpdateAvailable = hasUpdateAvailable,
                            premiumState = mainUiState.premiumState,
                            onGenerateM3uClick = { mainViewModel.generateAndSyncPremiumM3u() },
                            activeNavFocusRequester = activeNavFocusRequester
                        )
                    }
                }
            }

            // Full-screen Player Overlay (always edge-to-edge)
            if (isPlayingFullScreen) {
                BackHandler {
                    playerViewModel.stopPlayback()
                    isPlayingFullScreen = false
                }
                TVPlayerScreen(
                    viewModel = playerViewModel,
                    onBack = {
                        playerViewModel.stopPlayback()
                        isPlayingFullScreen = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SyncStatusBanner(
    isSyncing: Boolean,
    busyMessage: String,
    successMessage: String?,
    errorMessage: String?,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val isError = !isSyncing && !errorMessage.isNullOrBlank()
    val bgColor = when {
        isSyncing -> Color(0xFF15253B)
        isError -> Color(0xFF3A1A1A)
        else -> Color(0xFF133220)
    }
    val borderColor = when {
        isSyncing -> Color(0xFF29B6F6)
        isError -> Color(0xFFFF5252)
        else -> Color(0xFF00E676)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = Color(0xFF29B6F6),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = busyMessage,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (isError) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFFF5252),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = errorMessage,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF00E676),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = successMessage ?: "Sincronización completada",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!isSyncing) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isError) {
                    BannerActionButton(
                        text = "Reintentar",
                        icon = Icons.Default.Refresh,
                        onClick = onRetry
                    )
                    BannerActionButton(
                        text = "Configurar",
                        icon = Icons.Default.Settings,
                        onClick = onOpenSettings
                    )
                }
                BannerActionButton(
                    text = "Ocultar",
                    icon = Icons.Default.Close,
                    onClick = onDismiss
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppUpdateBanner(
    updateState: AppUpdateState,
    onInstallOrDownload: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDownloading = updateState.status == AppUpdateStatus.DOWNLOADING
    val isReady = updateState.status == AppUpdateStatus.READY_TO_INSTALL
    val versionLabel = updateState.latestVersionName?.let { "v$it" } ?: "nueva"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF13263A))
            .border(BorderStroke(1.dp, Color(0xFF29B6F6)), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isDownloading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = Color(0xFF29B6F6),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = Color(0xFF00E676),
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = when {
                    isDownloading -> "Descargando actualización $versionLabel (${(updateState.downloadProgress * 100).toInt()}%)..."
                    isReady -> "Actualización $versionLabel lista para instalar"
                    else -> "Nueva actualización disponible ($versionLabel)"
                },
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!isDownloading) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BannerActionButton(
                    text = if (isReady) "Instalar" else "Actualizar",
                    icon = Icons.Default.SystemUpdate,
                    onClick = onInstallOrDownload
                )
                BannerActionButton(
                    text = "Detalles",
                    icon = Icons.Default.Settings,
                    onClick = onOpenSettings
                )
                BannerActionButton(
                    text = "Ocultar",
                    icon = Icons.Default.Close,
                    onClick = onDismiss
                )
            }
        }
    }
}

@Composable
private fun BannerActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isFocused) Color(0xFF00E676) else Color(0xFF2A3447))
            .border(
                border = if (isFocused) BorderStroke(1.5.dp, Color.White) else BorderStroke(0.dp, Color.Transparent),
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = text,
            tint = if (isFocused) Color(0xFF0F141E) else Color.White,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            color = if (isFocused) Color(0xFF0F141E) else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TVSplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C1017)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF141C2B))
                    .border(BorderStroke(2.dp, Color(0xFF00E676)), RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Tv,
                    contentDescription = null,
                    tint = Color(0xFF00E676),
                    modifier = Modifier.size(52.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "FÚTBOL TV",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Transmisiones de Fútbol en Vivo & IPTV",
                color = Color(0xFFA0AEC0),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(28.dp))

            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = Color(0xFF00E676),
                strokeWidth = 3.dp
            )
        }
    }
}
