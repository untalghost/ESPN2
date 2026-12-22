package com.futboltv.espn.ui.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.futboltv.espn.data.iptv.premium.ListaPremiumClient
import com.futboltv.espn.data.iptv.premium.PremiumM3uAutoManager
import com.futboltv.espn.data.model.PlaylistType
import com.futboltv.espn.data.update.AppUpdateStatus
import com.futboltv.espn.ui.tv.components.ServerStatusBadge
import com.futboltv.espn.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    fallbackFocusRequester: FocusRequester? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    var newPluginUrl by remember { mutableStateOf("") }

    var selectedAccountType by remember { mutableStateOf(PlaylistType.XTREAM) }
    var accountName by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var m3uUrl by remember { mutableStateOf("") }

    var showGitHubTokenField by remember { mutableStateOf(false) }
    var githubTokenInput by remember { mutableStateOf("") }
    var githubTokenVisible by remember { mutableStateOf(false) }

    val serverToggleFocusRequester = remember { FocusRequester() }
    val generateM3uFocusRequester = remember { FocusRequester() }
    val checkUpdatesFocusRequester = remember { FocusRequester() }
    val addAccountFocusRequester = remember { FocusRequester() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101622))
    ) {
        // Fixed Status / Feedback Alert outside LazyColumn so item indices & focus never shift
        if (uiState.isLoading || uiState.message != null || uiState.error != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        uiState.error != null -> Color(0xFF3B1818)
                        uiState.isLoading -> Color(0xFF182838)
                        else -> Color(0xFF133220)
                    }
                ),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    when {
                        uiState.error != null -> Color(0xFFFF3D00)
                        uiState.isLoading -> Color(0xFF29B6F6)
                        else -> Color(0xFF00E676)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color(0xFF29B6F6),
                                strokeWidth = 2.5.dp
                            )
                        } else if (uiState.error != null) {
                            Icon(
                                imageVector = Icons.Default.Error,
                                contentDescription = null,
                                tint = Color(0xFFFF3D00),
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF00E676),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = uiState.error ?: uiState.message ?: "Cargando...",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (!uiState.isLoading) {
                        TVIconActionButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = Color.White.copy(alpha = 0.85f),
                            onClick = {
                                viewModel.clearMessage()
                                runCatching {
                                    (fallbackFocusRequester ?: serverToggleFocusRequester).requestFocus()
                                }
                            }
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Dns,
                            contentDescription = null,
                            tint = Color(0xFF00E676),
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "SERVIDOR WEB & CONFIGURACIÓN",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Gestión remota de listas IPTV y plugin de control vía navegador web",
                        color = Color(0xFFA0AEC0),
                        fontSize = 14.sp
                    )
                }
            }
        }

        // Web Server Control Card (10-Foot Experience URL Display)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF182030)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFF2C384E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "DIRECCIÓN DE CONTROL REMOTO WEB",
                                color = Color(0xFFA0AEC0),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = uiState.remoteUrl,
                                color = Color(0xFF00E676),
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        ServerStatusBadge(isRunning = uiState.isServerRunning)
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TVButton(
                            text = if (!uiState.isServerRunning) "INICIAR SERVIDOR" else "DETENER SERVIDOR",
                            icon = if (!uiState.isServerRunning) Icons.Default.PlayArrow else Icons.Default.Stop,
                            backgroundColor = if (!uiState.isServerRunning) Color(0xFF00C853) else Color(0xFFD50000),
                            contentColor = Color.White,
                            onClick = {
                                if (!uiState.isServerRunning) viewModel.startServer() else viewModel.stopServer()
                            },
                            modifier = Modifier.focusRequester(serverToggleFocusRequester)
                        )

                        TVButton(
                            text = "RELOAD STATS",
                            icon = Icons.Default.Refresh,
                            backgroundColor = Color(0xFF2D3748),
                            contentColor = Color.White,
                            onClick = { viewModel.loadSettings() }
                        )
                    }
                }
            }
        }

        // Instructions Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2A)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF25334A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF00E676).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCode2,
                            contentDescription = null,
                            tint = Color(0xFF00E676),
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column {
                        Text(
                            text = "Instrucciones de Uso Remoto",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "1. Asegúrate de estar conectado al mismo Wi-Fi que la TV.\n" +
                                   "2. Abre el navegador en tu teléfono o computadora e ingresa a: ${uiState.remoteUrl}\n" +
                                   "3. Sube tus listas M3U / Xtream Codes y gestiona tus canales y partidos en tiempo real.",
                            color = Color(0xFFCBD5E0),
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }

        // PlayList TV Auto M3U Generator Card
        item {
            val premiumState = uiState.premiumState
            var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

            LaunchedEffect(premiumState.expiresAtMillis, premiumState.currentUrl) {
                if (premiumState.currentUrl != null && premiumState.expiresAtMillis > 0L) {
                    while (true) {
                        nowMillis = System.currentTimeMillis()
                        delay(1_000L)
                    }
                }
            }

            val isExpired = premiumState.currentUrl != null &&
                premiumState.expiresAtMillis > 0L &&
                nowMillis >= premiumState.expiresAtMillis

            val statusBadgeText = when {
                premiumState.isGenerating -> "GENERANDO..."
                premiumState.isChecking -> "VERIFICANDO..."
                premiumState.currentUrl == null -> "SIN ENLACE"
                isExpired -> "EXPIRADO"
                else -> "ACTIVO"
            }
            val statusBadgeColor = when {
                premiumState.isGenerating || premiumState.isChecking -> Color(0xFF29B6F6)
                premiumState.currentUrl == null -> Color(0xFFA0AEC0)
                isExpired -> Color(0xFFFF5252)
                else -> Color(0xFF00E676)
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF182030)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF00E676).copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFF00E676),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "GENERADOR AUTOMÁTICO M3U (PlayList TV)",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Fuente: ${ListaPremiumClient.BASE_URL} • Genera, sincroniza y renueva automáticamente al expirar",
                                    color = Color(0xFFA0AEC0),
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(statusBadgeColor.copy(alpha = 0.15f))
                                .border(1.dp, statusBadgeColor, RoundedCornerShape(999.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = statusBadgeText,
                                color = statusBadgeColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }

                    if (!premiumState.currentUrl.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0F141E))
                                .border(1.dp, Color(0xFF2C384E), RoundedCornerShape(12.dp))
                                .padding(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = premiumState.currentUrl,
                                    color = Color(0xFF90CDF4),
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = statusBadgeColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Expira en: ${PremiumM3uAutoManager.formatRemainingTime(premiumState.expiresAtMillis, nowMillis)}",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        text = "• ${premiumState.channelCount} canales sincronizados",
                                        color = Color(0xFF00E676),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TVButton(
                            text = if (premiumState.isGenerating) {
                                "GENERANDO Y SINCRONIZANDO..."
                            } else if (premiumState.currentUrl == null) {
                                "GENERAR Y SINCRONIZAR ENLACE M3U"
                            } else {
                                "GENERAR NUEVO ENLACE M3U"
                            },
                            icon = Icons.Default.AutoAwesome,
                            backgroundColor = Color(0xFF00E676),
                            contentColor = Color(0xFF0F141E),
                            onClick = {
                                if (!premiumState.isGenerating) {
                                    viewModel.generateAndSyncPremiumM3u()
                                }
                            },
                            modifier = Modifier.focusRequester(generateM3uFocusRequester)
                        )

                        if (premiumState.currentUrl != null) {
                            TVButton(
                                text = "VERIFICAR / RENOVAR",
                                icon = Icons.Default.Refresh,
                                backgroundColor = Color(0xFF233044),
                                contentColor = Color.White,
                                onClick = {
                                    if (!premiumState.isGenerating && !premiumState.isChecking) {
                                        viewModel.checkAndRenewPremiumM3u()
                                    }
                                }
                            )
                        }

                        TVButton(
                            text = if (premiumState.autoRenewEnabled) {
                                "AUTO-RENOVAR: ACTIVADO"
                            } else {
                                "AUTO-RENOVAR: DESACTIVADO"
                            },
                            icon = Icons.Default.Autorenew,
                            backgroundColor = if (premiumState.autoRenewEnabled) Color(0xFF1B3B2B) else Color(0xFF2D3748),
                            contentColor = if (premiumState.autoRenewEnabled) Color(0xFF00E676) else Color(0xFFCBD5E0),
                            onClick = { viewModel.toggleAutoRenewPremiumM3u() }
                        )
                    }
                }
            }
        }

        // Auto-Update from GitHub Repository Card
        item {
            val uState = uiState.appUpdateState
            val isChecking = uState.status == AppUpdateStatus.CHECKING
            val isDownloading = uState.status == AppUpdateStatus.DOWNLOADING
            val isReadyToInstall = uState.status == AppUpdateStatus.READY_TO_INSTALL || !uState.downloadedApkPath.isNullOrBlank()

            val updateBadgeText = when (uState.status) {
                AppUpdateStatus.CHECKING -> "VERIFICANDO..."
                AppUpdateStatus.DOWNLOADING -> "DESCARGANDO ${(uState.downloadProgress * 100).toInt()}%"
                AppUpdateStatus.READY_TO_INSTALL -> "LISTA PARA INSTALAR"
                AppUpdateStatus.UPDATE_AVAILABLE -> "NUEVA VERSIÓN"
                AppUpdateStatus.UP_TO_DATE -> "ACTUALIZADO"
                AppUpdateStatus.ERROR -> "ERROR"
                AppUpdateStatus.IDLE -> "ACTIVO"
            }
            val updateBadgeColor = when (uState.status) {
                AppUpdateStatus.CHECKING, AppUpdateStatus.DOWNLOADING -> Color(0xFF29B6F6)
                AppUpdateStatus.READY_TO_INSTALL, AppUpdateStatus.UPDATE_AVAILABLE -> Color(0xFFFFD700)
                AppUpdateStatus.UP_TO_DATE, AppUpdateStatus.IDLE -> Color(0xFF00E676)
                AppUpdateStatus.ERROR -> Color(0xFFFF5252)
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF182030)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFF29B6F6).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF29B6F6).copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SystemUpdate,
                                    contentDescription = null,
                                    tint = Color(0xFF29B6F6),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "ACTUALIZACIÓN AUTOMÁTICA (GITHUB)",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Repo: ${uState.repo} • Instalada: v${uState.currentVersionName} (build ${uState.currentVersionCode} • ${uState.currentCommitSha})",
                                    color = Color(0xFFA0AEC0),
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(updateBadgeColor.copy(alpha = 0.15f))
                                .border(1.dp, updateBadgeColor, RoundedCornerShape(999.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = updateBadgeText,
                                color = updateBadgeColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }

                    val hasDetails = !uState.statusMessage.isNullOrBlank() ||
                        !uState.errorMessage.isNullOrBlank() ||
                        !uState.latestVersionName.isNullOrBlank() ||
                        !uState.latestCommitSha.isNullOrBlank() ||
                        isDownloading

                    if (hasDetails) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0F141E))
                                .border(1.dp, Color(0xFF2C384E), RoundedCornerShape(12.dp))
                                .padding(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!uState.latestVersionName.isNullOrBlank() || !uState.latestCommitSha.isNullOrBlank()) {
                                    val versionLabel = uState.latestVersionName?.let { "v$it" } ?: "—"
                                    val commitLabel = uState.latestCommitSha?.let { " • commit $it" } ?: ""
                                    val commitMsg = uState.latestCommitMessage?.let { " ($it)" } ?: ""
                                    Text(
                                        text = "Última versión en GitHub: $versionLabel$commitLabel$commitMsg",
                                        color = Color(0xFF90CDF4),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                val detailMessage = uState.errorMessage ?: uState.statusMessage
                                if (!detailMessage.isNullOrBlank()) {
                                    Text(
                                        text = detailMessage,
                                        color = if (uState.errorMessage != null) Color(0xFFFF8A80) else Color.White,
                                        fontSize = 13.sp
                                    )
                                }

                                if (isDownloading) {
                                    LinearProgressIndicator(
                                        progress = { uState.downloadProgress.coerceIn(0f, 1f) },
                                        color = Color(0xFF00E676),
                                        trackColor = Color(0xFF233044),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TVButton(
                            text = if (isChecking) "BUSCANDO..." else "BUSCAR ACTUALIZACIÓN",
                            icon = Icons.Default.Refresh,
                            backgroundColor = Color(0xFF29B6F6),
                            contentColor = Color(0xFF0F141E),
                            onClick = {
                                if (!isChecking && !isDownloading) {
                                    viewModel.checkForAppUpdates()
                                }
                            },
                            modifier = Modifier.focusRequester(checkUpdatesFocusRequester)
                        )

                        if (uState.updateAvailable || isReadyToInstall || isDownloading) {
                            TVButton(
                                text = when {
                                    isDownloading -> "DESCARGANDO ${(uState.downloadProgress * 100).toInt()}%"
                                    isReadyToInstall -> "INSTALAR ACTUALIZACIÓN"
                                    else -> "ACTUALIZAR AHORA"
                                },
                                icon = Icons.Default.SystemUpdate,
                                backgroundColor = Color(0xFF00E676),
                                contentColor = Color(0xFF0F141E),
                                onClick = {
                                    if (!isDownloading) {
                                        viewModel.downloadOrInstallAppUpdate()
                                    }
                                }
                            )
                        }

                        TVButton(
                            text = if (uState.autoUpdateEnabled) {
                                "AUTO-ACTUALIZAR: ACTIVADO"
                            } else {
                                "AUTO-ACTUALIZAR: DESACTIVADO"
                            },
                            icon = Icons.Default.Autorenew,
                            backgroundColor = if (uState.autoUpdateEnabled) Color(0xFF1B3B2B) else Color(0xFF2D3748),
                            contentColor = if (uState.autoUpdateEnabled) Color(0xFF00E676) else Color(0xFFCBD5E0),
                            onClick = { viewModel.toggleAutoUpdate() }
                        )

                        TVButton(
                            text = when {
                                showGitHubTokenField -> "OCULTAR TOKEN"
                                uState.hasTokenConfigured -> "TOKEN PRIVADO: OK"
                                else -> "TOKEN REPO PRIVADO"
                            },
                            icon = Icons.Default.Lock,
                            backgroundColor = if (uState.hasTokenConfigured) Color(0xFF1B3B2B) else Color(0xFF233044),
                            contentColor = if (uState.hasTokenConfigured) Color(0xFF00E676) else Color.White,
                            onClick = { showGitHubTokenField = !showGitHubTokenField }
                        )
                    }

                    if (showGitHubTokenField) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = githubTokenInput,
                                onValueChange = { githubTokenInput = it },
                                label = { Text("GitHub Token (solo si el repo es privado)", color = Color(0xFFA0AEC0)) },
                                placeholder = { Text("github_pat_... o ghp_...", color = Color(0xFF718096)) },
                                visualTransformation = if (githubTokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { githubTokenVisible = !githubTokenVisible }) {
                                        Icon(
                                            imageVector = if (githubTokenVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = if (githubTokenVisible) "Ocultar" else "Mostrar",
                                            tint = Color(0xFFA0AEC0)
                                        )
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF29B6F6),
                                    unfocusedBorderColor = Color(0xFF2C384E),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            TVButton(
                                text = "GUARDAR TOKEN",
                                icon = Icons.Default.CheckCircle,
                                backgroundColor = Color(0xFF00E676),
                                contentColor = Color(0xFF0F141E),
                                onClick = {
                                    viewModel.saveGitHubUpdateToken(githubTokenInput)
                                    githubTokenInput = ""
                                    showGitHubTokenField = false
                                    runCatching { checkUpdatesFocusRequester.requestFocus() }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Add IPTV Account Card (Xtream Codes / M3U)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF182030)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFF2C384E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF00E676).copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tv,
                                    contentDescription = null,
                                    tint = Color(0xFF00E676),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "AGREGAR CUENTA IPTV EN LA TV",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Ingresa tus credenciales Xtream Codes (Servidor, Usuario y Contraseña) o URL M3U",
                                    color = Color(0xFFA0AEC0),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Account Type Selector Tabs
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TVButton(
                            text = "XTREAM CODES (USUARIO / CONTRASEÑA)",
                            icon = Icons.Default.Lock,
                            backgroundColor = if (selectedAccountType == PlaylistType.XTREAM) Color(0xFF00E676) else Color(0xFF233044),
                            contentColor = if (selectedAccountType == PlaylistType.XTREAM) Color(0xFF0F141E) else Color.White,
                            onClick = { selectedAccountType = PlaylistType.XTREAM },
                            modifier = Modifier.focusRequester(addAccountFocusRequester)
                        )

                        TVButton(
                            text = "LISTA M3U / M3U8 (URL)",
                            icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                            backgroundColor = if (selectedAccountType == PlaylistType.M3U) Color(0xFF00E676) else Color(0xFF233044),
                            contentColor = if (selectedAccountType == PlaylistType.M3U) Color(0xFF0F141E) else Color.White,
                            onClick = { selectedAccountType = PlaylistType.M3U }
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (selectedAccountType == PlaylistType.XTREAM) {
                        // Xtream Codes Form (Server, User, Password)
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                OutlinedTextField(
                                    value = accountName,
                                    onValueChange = { accountName = it },
                                    label = { Text("Nombre (Opcional)", color = Color(0xFFA0AEC0)) },
                                    placeholder = { Text("ej. Mi IPTV VIP", color = Color(0xFF718096)) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E676),
                                        unfocusedBorderColor = Color(0xFF2C384E),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1f)
                                )

                                OutlinedTextField(
                                    value = serverUrl,
                                    onValueChange = { serverUrl = it },
                                    label = { Text("URL del Servidor (Obligatorio)", color = Color(0xFFA0AEC0)) },
                                    placeholder = { Text("http://servidor.com:8080", color = Color(0xFF718096)) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E676),
                                        unfocusedBorderColor = Color(0xFF2C384E),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1.5f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                OutlinedTextField(
                                    value = username,
                                    onValueChange = { username = it },
                                    label = { Text("Usuario", color = Color(0xFFA0AEC0)) },
                                    placeholder = { Text("Nombre de usuario", color = Color(0xFF718096)) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFFA0AEC0))
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E676),
                                        unfocusedBorderColor = Color(0xFF2C384E),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1f)
                                )

                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = { Text("Contraseña", color = Color(0xFFA0AEC0)) },
                                    placeholder = { Text("Contraseña de la cuenta", color = Color(0xFF718096)) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFA0AEC0))
                                    },
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                            Icon(
                                                imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                contentDescription = if (passwordVisible) "Ocultar" else "Mostrar",
                                                tint = Color(0xFFA0AEC0)
                                            )
                                        }
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E676),
                                        unfocusedBorderColor = Color(0xFF2C384E),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TVButton(
                                    text = "CONECTAR Y SINCRONIZAR CANALES",
                                    icon = Icons.Default.Add,
                                    backgroundColor = Color(0xFF00E676),
                                    contentColor = Color(0xFF0F141E),
                                    onClick = {
                                        viewModel.addXtreamPlaylist(
                                            name = accountName,
                                            serverUrl = serverUrl,
                                            username = username,
                                            password = password
                                        )
                                        accountName = ""
                                        serverUrl = ""
                                        username = ""
                                        password = ""
                                    }
                                )
                            }
                        }
                    } else {
                        // M3U Form
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                OutlinedTextField(
                                    value = accountName,
                                    onValueChange = { accountName = it },
                                    label = { Text("Nombre de la lista (Opcional)", color = Color(0xFFA0AEC0)) },
                                    placeholder = { Text("ej. Deportes M3U", color = Color(0xFF718096)) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E676),
                                        unfocusedBorderColor = Color(0xFF2C384E),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1f)
                                )

                                OutlinedTextField(
                                    value = m3uUrl,
                                    onValueChange = { m3uUrl = it },
                                    label = { Text("URL de la lista M3U / M3U8", color = Color(0xFFA0AEC0)) },
                                    placeholder = { Text("https://servidor.com/lista.m3u", color = Color(0xFF718096)) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF00E676),
                                        unfocusedBorderColor = Color(0xFF2C384E),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    modifier = Modifier.weight(2f)
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TVButton(
                                    text = "CARGAR Y SINCRONIZAR M3U",
                                    icon = Icons.Default.Add,
                                    backgroundColor = Color(0xFF00E676),
                                    contentColor = Color(0xFF0F141E),
                                    onClick = {
                                        viewModel.addM3uPlaylist(
                                            name = accountName,
                                            url = m3uUrl
                                        )
                                        accountName = ""
                                        m3uUrl = ""
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Loaded Playlists Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                        contentDescription = null,
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "LISTAS IPTV CARGADAS (${uiState.playlists.size})",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${uiState.channelCount} Canales en Total",
                    color = Color(0xFFA0AEC0),
                    fontSize = 13.sp
                )
            }
        }

        // Playlists List
        if (uiState.playlists.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF182030))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay listas IPTV cargadas aún. Genera un enlace M3U automático, agrega una cuenta arriba o desde ${uiState.remoteUrl}",
                        color = Color(0xFFA0AEC0),
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            items(
                items = uiState.playlists,
                key = { it.id }
            ) { playlist ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF182030)),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFF2C384E)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = playlist.name,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tipo: ${playlist.type} • ${playlist.channelCount} Canales",
                                color = Color(0xFF00E676),
                                fontSize = 13.sp
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TVButton(
                                text = "Sincronizar",
                                icon = Icons.Default.Refresh,
                                backgroundColor = Color(0xFF233044),
                                contentColor = Color.White,
                                onClick = { viewModel.syncPlaylist(playlist.id) }
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            TVIconActionButton(
                                icon = Icons.Default.Delete,
                                contentDescription = "Eliminar",
                                tint = Color(0xFFFF3D00),
                                onClick = {
                                    viewModel.deletePlaylist(playlist.id)
                                    runCatching {
                                        (fallbackFocusRequester ?: generateM3uFocusRequester).requestFocus()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Custom Plugin URLs Section Header
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Extension,
                    contentDescription = null,
                    tint = Color(0xFF00E676),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "PLUGINS & FUENTES PERSONALIZADAS",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Add Custom Plugin Input
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newPluginUrl,
                    onValueChange = { newPluginUrl = it },
                    placeholder = { Text("http://servidor-plugin.com/api", color = Color(0xFF718096)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF00E676),
                        unfocusedBorderColor = Color(0xFF2C384E),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                TVButton(
                    text = "AGREGAR",
                    icon = Icons.Default.Add,
                    backgroundColor = Color(0xFF00E676),
                    contentColor = Color(0xFF0F141E),
                    onClick = {
                        viewModel.addCustomPluginUrl(newPluginUrl)
                        newPluginUrl = ""
                    }
                )
            }
        }

        // Plugin URLs List
        if (uiState.serverConfig.customPluginUrls.isNotEmpty()) {
            items(uiState.serverConfig.customPluginUrls) { url ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF182030))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = url,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                    TVIconActionButton(
                        icon = Icons.Default.Delete,
                        contentDescription = "Eliminar Plugin",
                        tint = Color(0xFFFF3D00),
                        onClick = {
                            viewModel.removeCustomPluginUrl(url)
                            runCatching {
                                (fallbackFocusRequester ?: addAccountFocusRequester).requestFocus()
                            }
                        }
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun TVIconActionButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isFocused) Color(0xFF00E676) else Color(0xFF233044))
            .border(
                border = if (isFocused) BorderStroke(2.dp, Color.White) else BorderStroke(0.dp, Color.Transparent),
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isFocused) Color(0xFF0F141E) else tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun TVButton(
    text: String,
    icon: ImageVector,
    backgroundColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 150),
        label = "btnScale"
    )

    val interactionSource = remember { MutableInteractionSource() }

    val activeBg = if (isFocused) Color(0xFF00E676) else backgroundColor
    val activeContent = if (isFocused) Color(0xFF0F141E) else contentColor

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(activeBg)
            .border(
                border = if (isFocused) BorderStroke(2.dp, Color.White) else BorderStroke(0.dp, Color.Transparent),
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = activeContent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                color = activeContent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
