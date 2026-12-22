package com.futboltv.espn.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.futboltv.espn.ui.viewmodel.TVPlayerViewModel
import kotlinx.coroutines.delay

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(UnstableApi::class)
@Composable
fun TVPlayerScreen(
    viewModel: TVPlayerViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val view = LocalView.current
    val context = LocalContext.current
    val inputModeManager = LocalInputModeManager.current
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused

    val playerSurfaceFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val audioButtonFocusRequester = remember { FocusRequester() }
    val qualityButtonFocusRequester = remember { FocusRequester() }
    val errorRetryFocusRequester = remember { FocusRequester() }
    val errorBackFocusRequester = remember { FocusRequester() }

    var hasPlayerFocus by remember { mutableStateOf(false) }
    var lastDialogSource by remember { mutableStateOf<String?>(null) }

    // Keep screen awake (prevent Android TV screensaver / sleep while watching)
    DisposableEffect(view, context) {
        val prevKeepScreenOn = view.keepScreenOn
        view.keepScreenOn = true
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            view.keepScreenOn = prevKeepScreenOn
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Handle Back cleanly: close dialogs -> hide OSD -> exit player
    BackHandler(
        enabled = uiState.showAudioDialog || uiState.showQualityDialog || uiState.isOsdVisible
    ) {
        when {
            uiState.showAudioDialog -> viewModel.toggleAudioDialog(false)
            uiState.showQualityDialog -> viewModel.toggleQualityDialog(false)
            uiState.isOsdVisible -> viewModel.hideOsd()
        }
    }

    // Move focus reliably between video surface, OSD controls, dialogs, and error state
    LaunchedEffect(
        isWindowFocused,
        uiState.isOsdVisible,
        uiState.showAudioDialog,
        uiState.showQualityDialog,
        uiState.errorMessage
    ) {
        if (!isWindowFocused) return@LaunchedEffect
        when {
            uiState.errorMessage != null -> {
                delay(30)
                runCatching { errorRetryFocusRequester.requestFocus() }
            }
            uiState.showAudioDialog || uiState.showQualityDialog -> {
                // Dialog manages its own focus
            }
            uiState.isOsdVisible -> {
                val target = when (lastDialogSource) {
                    "audio" -> audioButtonFocusRequester
                    "quality" -> qualityButtonFocusRequester
                    else -> playPauseFocusRequester
                }
                delay(40)
                runCatching { target.requestFocus() }
                delay(80)
                if (!hasPlayerFocus) {
                    runCatching { target.requestFocus() }
                }
                lastDialogSource = null
            }
            else -> {
                runCatching { playerSurfaceFocusRequester.requestFocus() }
                delay(170)
                if (!hasPlayerFocus) {
                    runCatching { playerSurfaceFocusRequester.requestFocus() }
                }
            }
        }
    }

    val isSurfaceInteractive = !uiState.isOsdVisible &&
        !uiState.showAudioDialog &&
        !uiState.showQualityDialog &&
        uiState.errorMessage == null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onFocusChanged { hasPlayerFocus = it.hasFocus }
            .focusProperties {
                onExit = { cancelFocusChange() }
            }
            .focusGroup()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    val code = event.nativeKeyEvent.keyCode
                    inputModeManager.requestInputMode(InputMode.Keyboard)

                    if (event.nativeKeyEvent.repeatCount == 0) {
                        when (code) {
                            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                viewModel.togglePlayPause()
                                return@onPreviewKeyEvent true
                            }
                            KeyEvent.KEYCODE_CHANNEL_UP -> {
                                viewModel.previousChannel()
                                return@onPreviewKeyEvent true
                            }
                            KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                                viewModel.nextChannel()
                                return@onPreviewKeyEvent true
                            }
                        }
                    }

                    // Self-heal if player focus was ever dropped (e.g. after dialog/animation/touch)
                    if (!hasPlayerFocus && !uiState.showAudioDialog && !uiState.showQualityDialog) {
                        val isDpadNav = code == KeyEvent.KEYCODE_DPAD_UP ||
                            code == KeyEvent.KEYCODE_DPAD_DOWN ||
                            code == KeyEvent.KEYCODE_DPAD_LEFT ||
                            code == KeyEvent.KEYCODE_DPAD_RIGHT
                        val isDpadSelect = code == KeyEvent.KEYCODE_DPAD_CENTER ||
                            code == KeyEvent.KEYCODE_ENTER ||
                            code == KeyEvent.KEYCODE_NUMPAD_ENTER
                        if (isDpadNav || isDpadSelect) {
                            when {
                                uiState.errorMessage != null -> {
                                    runCatching { errorRetryFocusRequester.requestFocus() }
                                    return@onPreviewKeyEvent true
                                }
                                uiState.isOsdVisible -> {
                                    runCatching { playPauseFocusRequester.requestFocus() }
                                    return@onPreviewKeyEvent true
                                }
                                event.nativeKeyEvent.repeatCount == 0 -> {
                                    runCatching { playerSurfaceFocusRequester.requestFocus() }
                                    when (code) {
                                        KeyEvent.KEYCODE_DPAD_UP -> viewModel.previousChannel()
                                        KeyEvent.KEYCODE_DPAD_DOWN -> viewModel.nextChannel()
                                        KeyEvent.KEYCODE_DPAD_LEFT,
                                        KeyEvent.KEYCODE_DPAD_RIGHT,
                                        KeyEvent.KEYCODE_DPAD_CENTER,
                                        KeyEvent.KEYCODE_ENTER,
                                        KeyEvent.KEYCODE_NUMPAD_ENTER -> viewModel.showOsd()
                                    }
                                    return@onPreviewKeyEvent true
                                }
                            }
                        }
                    }
                }
                false
            }
    ) {
        // Video Surface + Idle Remote Handler (Sibling of OSD, never intercepts OSD button clicks!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties { canFocus = isSurfaceInteractive }
                .focusRequester(playerSurfaceFocusRequester)
                .onKeyEvent { event ->
                    if (!isSurfaceInteractive) return@onKeyEvent false
                    val native = event.nativeKeyEvent
                    when {
                        event.type == KeyEventType.KeyDown && native.repeatCount == 0 -> {
                            when (native.keyCode) {
                                KeyEvent.KEYCODE_DPAD_UP -> {
                                    viewModel.previousChannel()
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_DOWN -> {
                                    viewModel.nextChannel()
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_LEFT,
                                KeyEvent.KEYCODE_DPAD_RIGHT,
                                KeyEvent.KEYCODE_DPAD_CENTER,
                                KeyEvent.KEYCODE_ENTER,
                                KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                    viewModel.showOsd()
                                    true
                                }
                                else -> false
                            }
                        }
                        event.type == KeyEventType.KeyUp -> {
                            when (native.keyCode) {
                                KeyEvent.KEYCODE_BACK -> {
                                    onBack()
                                    true
                                }
                                else -> false
                            }
                        }
                        else -> false
                    }
                }
                .focusable(enabled = isSurfaceInteractive)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (uiState.isOsdVisible) viewModel.hideOsd() else viewModel.showOsd()
                        }
                    )
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = viewModel.player
                        useController = false
                        keepScreenOn = true
                        isFocusable = false
                        isFocusableInTouchMode = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    }
                },
                update = { playerView ->
                    if (playerView.player !== viewModel.player) {
                        playerView.player = viewModel.player
                    }
                    val targetResize = uiState.aspectRatio.resizeMode
                    if (playerView.resizeMode != targetResize) {
                        playerView.resizeMode = targetResize
                    }
                    if (!playerView.keepScreenOn) {
                        playerView.keepScreenOn = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Buffering Indicator
        if (uiState.isBuffering) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF00E676))
            }
        }

        // OSD Overlay (isolated focus scope so D-pad Left/Right/OK navigate & trigger buttons directly)
        AnimatedVisibility(
            visible = uiState.isOsdVisible && uiState.errorMessage == null,
            enter = fadeIn(tween(150)) + slideInVertically(tween(150)) { it / 3 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 3 }
        ) {
            PlayerOsdOverlay(
                uiState = uiState,
                playPauseFocusRequester = playPauseFocusRequester,
                audioFocusRequester = audioButtonFocusRequester,
                qualityFocusRequester = qualityButtonFocusRequester,
                onUserInteraction = { viewModel.keepOsdAlive() },
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onToggleAspectRatio = { viewModel.toggleAspectRatio() },
                onShowAudio = {
                    lastDialogSource = "audio"
                    viewModel.toggleAudioDialog(show = true)
                },
                onShowQuality = {
                    lastDialogSource = "quality"
                    viewModel.toggleQualityDialog(show = true)
                },
                onNextChannel = { viewModel.nextChannel(keepOsdVisible = true) },
                onPrevChannel = { viewModel.previousChannel(keepOsdVisible = true) }
            )
        }

        // Failover Notice
        uiState.failoverNotice?.let { notice ->
            Text(
                text = notice,
                color = Color(0xFFFFD700),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp)
                    .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }

        // Error Message
        uiState.errorMessage?.let { error ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xFF141B29).copy(alpha = 0.95f), RoundedCornerShape(16.dp))
                    .border(BorderStroke(1.dp, Color(0xFF2D3748)), RoundedCornerShape(16.dp))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Error,
                    contentDescription = null,
                    tint = Color(0xFFFF5252),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = error,
                    color = Color.White,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OsdControlButton(
                        icon = Icons.Default.Refresh,
                        label = "Reintentar ahora",
                        onClick = { viewModel.retryCurrentStream() },
                        modifier = Modifier
                            .focusRequester(errorRetryFocusRequester)
                            .focusProperties {
                                left = FocusRequester.Cancel
                                right = errorBackFocusRequester
                            }
                    )
                    OsdControlButton(
                        icon = Icons.AutoMirrored.Filled.NavigateBefore,
                        label = "Volver",
                        onClick = onBack,
                        modifier = Modifier
                            .focusRequester(errorBackFocusRequester)
                            .focusProperties {
                                left = errorRetryFocusRequester
                                right = FocusRequester.Cancel
                            }
                    )
                }
            }
        }

        // Audio Selection Dialog
        if (uiState.showAudioDialog) {
            val audioOptions = if (uiState.audioTracks.isEmpty()) {
                listOf("Audio predeterminado")
            } else {
                uiState.audioTracks.map { it.label }
            }
            val selectedAudio = if (uiState.audioTracks.isEmpty()) {
                0
            } else {
                uiState.selectedAudioTrackIndex ?: 0
            }
            TrackSelectionDialog(
                title = "Seleccionar Audio",
                options = audioOptions,
                selectedIndex = selectedAudio,
                onSelect = { index ->
                    if (uiState.audioTracks.isEmpty()) {
                        viewModel.toggleAudioDialog(false)
                    } else {
                        viewModel.selectAudioTrack(index)
                    }
                },
                onDismiss = { viewModel.toggleAudioDialog(show = false) }
            )
        }

        // Quality Selection Dialog
        if (uiState.showQualityDialog) {
            val qualityOptions = if (uiState.videoQualities.isEmpty()) {
                listOf("Automático (Única calidad disponible)")
            } else {
                listOf("Automático") + uiState.videoQualities.map { it.label }
            }
            val selectedQuality = if (uiState.videoQualities.isEmpty() || uiState.selectedVideoQualityIndex == null) {
                0
            } else {
                uiState.selectedVideoQualityIndex!! + 1
            }
            TrackSelectionDialog(
                title = "Calidad de Video",
                options = qualityOptions,
                selectedIndex = selectedQuality,
                onSelect = { index ->
                    if (index == 0 || uiState.videoQualities.isEmpty()) {
                        viewModel.selectVideoQuality(null)
                    } else {
                        viewModel.selectVideoQuality(index - 1)
                    }
                },
                onDismiss = { viewModel.toggleQualityDialog(show = false) }
            )
        }
    }
}

@Composable
private fun PlayerOsdOverlay(
    uiState: TVPlayerUiState,
    playPauseFocusRequester: FocusRequester,
    audioFocusRequester: FocusRequester,
    qualityFocusRequester: FocusRequester,
    onUserInteraction: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleAspectRatio: () -> Unit,
    onShowAudio: () -> Unit,
    onShowQuality: () -> Unit,
    onNextChannel: () -> Unit,
    onPrevChannel: () -> Unit
) {
    val context = LocalContext.current
    val currentQualityLabel = uiState.selectedVideoQualityIndex
        ?.let { idx -> uiState.videoQualities.getOrNull(idx)?.label }
        ?: "Auto"

    val prevFocusRequester = remember { FocusRequester() }
    val nextFocusRequester = remember { FocusRequester() }
    val aspectFocusRequester = remember { FocusRequester() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)),
                    startY = 260f
                )
            )
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    onUserInteraction()
                }
                false
            }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 44.dp, vertical = 32.dp)
        ) {
            // Channel Info
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1B2232))
                        .border(BorderStroke(1.dp, Color(0xFF2D3748)), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val logoUrl = uiState.currentChannel?.logoUrl
                    if (!logoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = remember(logoUrl) {
                                ImageRequest.Builder(context)
                                    .data(logoUrl)
                                    .size(128)
                                    .crossfade(false)
                                    .build()
                            },
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text(
                            text = "TV",
                            color = Color(0xFF00E676),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.currentChannel?.category?.ifBlank { uiState.currentChannel.groupTitle } ?: "En Vivo",
                        color = Color(0xFF00E676),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = uiState.currentChannel?.name ?: "Canal en Vivo",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Match Overlay if applicable
            uiState.currentMatch?.let { match ->
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(text = "EN VIVO", color = Color(0xFFFF5252), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "${match.homeTeam} vs ${match.awayTeam}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Controls Row (scrollable + explicit D-pad Left/Right chain across all 6 buttons)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .widthIn(min = maxWidth)
                        .focusGroup()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OsdControlButton(
                            icon = Icons.AutoMirrored.Filled.NavigateBefore,
                            label = "Anterior",
                            onClick = onPrevChannel,
                            modifier = Modifier
                                .focusRequester(prevFocusRequester)
                                .focusProperties {
                                    left = FocusRequester.Cancel
                                    right = playPauseFocusRequester
                                    up = FocusRequester.Cancel
                                    down = FocusRequester.Cancel
                                }
                        )
                        OsdControlButton(
                            icon = if (uiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            label = if (uiState.isPlaying) "Pausar" else "Reproducir",
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .focusRequester(playPauseFocusRequester)
                                .focusProperties {
                                    left = prevFocusRequester
                                    right = nextFocusRequester
                                    up = FocusRequester.Cancel
                                    down = FocusRequester.Cancel
                                }
                        )
                        OsdControlButton(
                            icon = Icons.AutoMirrored.Filled.NavigateNext,
                            label = "Siguiente",
                            onClick = onNextChannel,
                            modifier = Modifier
                                .focusRequester(nextFocusRequester)
                                .focusProperties {
                                    left = playPauseFocusRequester
                                    right = audioFocusRequester
                                    up = FocusRequester.Cancel
                                    down = FocusRequester.Cancel
                                }
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OsdControlButton(
                            icon = Icons.Default.AudioFile,
                            label = "Audio",
                            onClick = onShowAudio,
                            modifier = Modifier
                                .focusRequester(audioFocusRequester)
                                .focusProperties {
                                    left = nextFocusRequester
                                    right = qualityFocusRequester
                                    up = FocusRequester.Cancel
                                    down = FocusRequester.Cancel
                                }
                        )
                        OsdControlButton(
                            icon = Icons.Default.HighQuality,
                            label = "Calidad ($currentQualityLabel)",
                            onClick = onShowQuality,
                            modifier = Modifier
                                .focusRequester(qualityFocusRequester)
                                .focusProperties {
                                    left = audioFocusRequester
                                    right = aspectFocusRequester
                                    up = FocusRequester.Cancel
                                    down = FocusRequester.Cancel
                                }
                        )
                        OsdControlButton(
                            icon = Icons.Default.AspectRatio,
                            label = uiState.aspectRatio.label,
                            onClick = onToggleAspectRatio,
                            modifier = Modifier
                                .focusRequester(aspectFocusRequester)
                                .focusProperties {
                                    left = qualityFocusRequester
                                    right = FocusRequester.Cancel
                                    up = FocusRequester.Cancel
                                    down = FocusRequester.Cancel
                                }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "◄ ► Navegar controles  •  OK Seleccionar  •  ▲ ▼ Cambiar canal (sin menú)  •  Atrás Ocultar",
                color = Color(0xFFA0AEC0),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun OsdControlButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1.0f,
        animationSpec = tween(durationMillis = 120),
        label = "osdBtnScale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = if (isFocused) Color(0xFF00E676) else Color(0xFF1B2232).copy(alpha = 0.9f)
    val contentColor = if (isFocused) Color(0xFF0C1017) else Color.White

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(
                border = if (isFocused) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, Color(0xFF2D3748)),
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun TrackSelectionDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val initialIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    val itemFocusRequesters = remember(options.size) { List(options.size) { FocusRequester() } }

    LaunchedEffect(options.size, initialIndex) {
        itemFocusRequesters.getOrNull(initialIndex)?.let { requester ->
            runCatching { requester.requestFocus() }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .width(360.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF141B29))
                .border(BorderStroke(1.5.dp, Color(0xFF2D3748)), RoundedCornerShape(18.dp))
                .padding(20.dp)
        ) {
            Column {
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 14.dp)
                )

                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    options.forEachIndexed { index, option ->
                        val isSelected = index == selectedIndex
                        var isFocused by remember { mutableStateOf(false) }
                        val interactionSource = remember { MutableInteractionSource() }

                        val bgColor = when {
                            isFocused -> Color(0xFF00E676)
                            isSelected -> Color(0xFF233044)
                            else -> Color(0xFF1B2232)
                        }
                        val textColor = when {
                            isFocused -> Color(0xFF0C1017)
                            isSelected -> Color(0xFF00E676)
                            else -> Color.White
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(itemFocusRequesters[index])
                                .clip(RoundedCornerShape(10.dp))
                                .background(bgColor)
                                .border(
                                    border = if (isFocused) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, Color(0xFF2C364C)),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .onFocusChanged { isFocused = it.isFocused }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onSelect(index) }
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = option,
                                color = textColor,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Seleccionado",
                                    tint = textColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
