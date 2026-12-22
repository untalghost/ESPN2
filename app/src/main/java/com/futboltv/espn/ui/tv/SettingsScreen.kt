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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.Settings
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
import com.futboltv.espn.ui.viewmodel.SettingsTab
import com.futboltv.espn.ui.viewmodel.SettingsUiState
import com.futboltv.espn.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatLastCheck(millis: Long): String {
    if (millis <= 0L) return "Nunca"
    return SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(millis))
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    selectedTab: SettingsTab = SettingsTab.PLAYLISTS,
    onSelectTab: (SettingsTab) -> Unit = {},
    fallbackFocusRequester: FocusRequester? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val hasUpdateDot = uiState.appUpdateState.updateAvailable ||
        uiState.appUpdateState.status == AppUpdateStatus.UPDATE_AVAILABLE ||
        uiState.appUpdateState.status == AppUpdateStatus.READY_TO_INSTALL

    val tabFocusRequester = remember { FocusRequester() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101622))
    ) {
        val isTwoPane = maxWidth >= 680.dp
        val isExtraWide = maxWidth >= 960.dp
        val isCompactContent = maxWidth < 900.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Feedback banner (pinned above content so focus never jumps)
            if (uiState.isLoading || uiState.message != null || uiState.error != null) {
                SettingsFeedbackBanner(
                    isLoading = uiState.isLoading,
                    message = uiState.message,
                    error = uiState.error,
                    onDismiss = {
                        viewModel.clearMessage()
                        runCatching { (fallbackFocusRequester ?: tabFocusRequester).requestFocus() }
                    }
                )
            }

            if (isTwoPane) {
                // Comfortable Smart-TV Master-Detail Layout
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Left category menu
                    Column(
                        modifier = Modifier
                            .width(if (isExtraWide) 236.dp else 196.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF131A29))
                            .border(1.dp, Color(0xFF212D42), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = Color(0xFF00E676),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "AJUSTES",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            )
                        }

                        SettingsTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            SettingsCategoryTile(
                                tab = tab,
                                subtitle = categorySubtitle(tab, uiState),
                                isSelected = isSelected,
                                statusDotColor = categoryDotColor(tab, uiState, hasUpdateDot),
                                onClick = { onSelectTab(tab) },
                                modifier = if (isSelected) Modifier.focusRequester(tabFocusRequester) else Modifier
                            )
                        }
                    }

                    // Right dedicated detail panel
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item(key = selectedTab.name) {
                            SettingsTabDetailContent(
                                tab = selectedTab,
                                uiState = uiState,
                                isCompact = isCompactContent,
                                viewModel = viewModel,
                                fallbackFocusRequester = fallbackFocusRequester ?: tabFocusRequester
                            )
                        }
                    }
                }
            } else {
                // Narrow screen / portrait phone: clean pill tabs + full-width panel
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "AJUSTES",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(SettingsTab.entries) { tab ->
                            val isSelected = selectedTab == tab
                            SettingsTabPill(
                                tab = tab,
                                isSelected = isSelected,
                                statusDotColor = categoryDotColor(tab, uiState, hasUpdateDot),
                                onClick = { onSelectTab(tab) },
                                modifier = if (isSelected) Modifier.focusRequester(tabFocusRequester) else Modifier
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = selectedTab.name) {
                            SettingsTabDetailContent(
                                tab = selectedTab,
                                uiState = uiState,
                                isCompact = true,
                                viewModel = viewModel,
                                fallbackFocusRequester = fallbackFocusRequester ?: tabFocusRequester
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun categoryIcon(tab: SettingsTab): ImageVector = when (tab) {
    SettingsTab.PLAYLISTS -> Icons.AutoMirrored.Filled.PlaylistPlay
    SettingsTab.AUTO_M3U -> Icons.Default.AutoAwesome
    SettingsTab.SERVER -> Icons.Default.Dns
    SettingsTab.UPDATES -> Icons.Default.SystemUpdate
}

private fun categorySubtitle(tab: SettingsTab, uiState: SettingsUiState): String = when (tab) {
    SettingsTab.PLAYLISTS -> "${uiState.playlists.size} listas • ${uiState.channelCount} canales"
    SettingsTab.AUTO_M3U -> when {
        uiState.premiumState.isGenerating -> "Generando..."
        uiState.premiumState.currentUrl != null -> "Enlace activo"
        else -> "Auto-generar M3U"
    }
    SettingsTab.SERVER -> if (uiState.isServerRunning) "Activo :${uiState.port}" else "Detenido"
    SettingsTab.UPDATES -> if (uiState.appUpdateState.updateAvailable) {
        "Nueva v${uiState.appUpdateState.latestVersionName ?: ""}"
    } else {
        "v${uiState.appUpdateState.currentVersionName}"
    }
}

private fun categoryDotColor(
    tab: SettingsTab,
    uiState: SettingsUiState,
    hasUpdateDot: Boolean
): Color? = when (tab) {
    SettingsTab.SERVER -> if (uiState.isServerRunning) Color(0xFF00E676) else Color(0xFFFF5252)
    SettingsTab.UPDATES -> if (hasUpdateDot) Color(0xFFFFD700) else Color(0xFF00E676)
    SettingsTab.AUTO_M3U -> if (uiState.premiumState.currentUrl != null) Color(0xFF00E676) else null
    SettingsTab.PLAYLISTS -> null
}

@Composable
private fun SettingsTabDetailContent(
    tab: SettingsTab,
    uiState: SettingsUiState,
    isCompact: Boolean,
    viewModel: SettingsViewModel,
    fallbackFocusRequester: FocusRequester
) {
    when (tab) {
        SettingsTab.PLAYLISTS -> PlaylistsSettingsPanel(
            uiState = uiState,
            isCompact = isCompact,
            viewModel = viewModel,
            fallbackFocusRequester = fallbackFocusRequester
        )
        SettingsTab.AUTO_M3U -> AutoM3uSettingsPanel(
            uiState = uiState,
            viewModel = viewModel
        )
        SettingsTab.SERVER -> ServerSettingsPanel(
            uiState = uiState,
            isCompact = isCompact,
            viewModel = viewModel,
            fallbackFocusRequester = fallbackFocusRequester
        )
        SettingsTab.UPDATES -> UpdatesSettingsPanel(
            uiState = uiState,
            isCompact = isCompact,
            viewModel = viewModel
        )
    }
}

@Composable
private fun SettingsCategoryTile(
    tab: SettingsTab,
    subtitle: String,
    isSelected: Boolean,
    statusDotColor: Color?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1.0f,
        animationSpec = tween(durationMillis = 120),
        label = "settingsTileScale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = when {
        isFocused -> Color(0xFF00E676)
        isSelected -> Color(0xFF1F2D45)
        else -> Color.Transparent
    }
    val titleColor = when {
        isFocused -> Color(0xFF0B0F17)
        isSelected -> Color.White
        else -> Color(0xFFD5DFEC)
    }
    val subColor = when {
        isFocused -> Color(0xFF0B0F17).copy(alpha = 0.78f)
        isSelected -> Color(0xFF00E676)
        else -> Color(0xFF7D90AB)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(
                border = if (isFocused) BorderStroke(2.dp, Color.White) else BorderStroke(0.dp, Color.Transparent),
                shape = RoundedCornerShape(14.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = categoryIcon(tab),
            contentDescription = tab.title,
            tint = if (isFocused) Color(0xFF0B0F17) else if (isSelected) Color(0xFF00E676) else Color(0xFF8FA0B8),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tab.title,
                color = titleColor,
                fontSize = 13.5.sp,
                fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = subColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (statusDotColor != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isFocused) Color(0xFF0B0F17) else statusDotColor)
            )
        }
    }
}

@Composable
private fun SettingsTabPill(
    tab: SettingsTab,
    isSelected: Boolean,
    statusDotColor: Color?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val bgColor = when {
        isFocused -> Color(0xFF00E676)
        isSelected -> Color(0xFF20304A)
        else -> Color(0xFF172030)
    }
    val contentColor = when {
        isFocused -> Color(0xFF0B0F17)
        isSelected -> Color(0xFF00E676)
        else -> Color(0xFFCBD5E0)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
                border = if (isFocused) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, Color(0xFF2B3850)),
                shape = RoundedCornerShape(16.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = categoryIcon(tab),
            contentDescription = tab.title,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = tab.title,
            color = contentColor,
            fontSize = 12.5.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
        if (statusDotColor != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isFocused) Color(0xFF0B0F17) else statusDotColor)
            )
        }
    }
}

@Composable
private fun SettingsFeedbackBanner(
    isLoading: Boolean,
    message: String?,
    error: String?,
    onDismiss: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = when {
                error != null -> Color(0xFF3B1818)
                isLoading -> Color(0xFF182838)
                else -> Color(0xFF133220)
            }
        ),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            when {
                error != null -> Color(0xFFFF5252)
                isLoading -> Color(0xFF29B6F6)
                else -> Color(0xFF00E676)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color(0xFF29B6F6),
                        strokeWidth = 2.dp
                    )
                } else if (error != null) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = null,
                        tint = Color(0xFFFF5252),
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = error ?: message ?: "Cargando...",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isLoading) {
                Spacer(modifier = Modifier.width(8.dp))
                TVIconActionButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Cerrar",
                    tint = Color.White.copy(alpha = 0.85f),
                    onClick = onDismiss
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaylistsSettingsPanel(
    uiState: SettingsUiState,
    isCompact: Boolean,
    viewModel: SettingsViewModel,
    fallbackFocusRequester: FocusRequester
) {
    var selectedAccountType by remember { mutableStateOf(PlaylistType.XTREAM) }
    var accountName by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var m3uUrl by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Add IPTV Account Card
        SettingsPanelCard(
            icon = Icons.Default.Tv,
            iconTint = Color(0xFF00E676),
            title = "Agregar cuenta IPTV",
            subtitle = "Conecta tus credenciales Xtream Codes o pega una URL M3U / M3U8"
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TVButton(
                    text = "Xtream Codes",
                    icon = Icons.Default.Lock,
                    backgroundColor = if (selectedAccountType == PlaylistType.XTREAM) Color(0xFF00E676) else Color(0xFF233044),
                    contentColor = if (selectedAccountType == PlaylistType.XTREAM) Color(0xFF0B0F17) else Color.White,
                    onClick = { selectedAccountType = PlaylistType.XTREAM }
                )
                TVButton(
                    text = "Lista M3U / M3U8",
                    icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                    backgroundColor = if (selectedAccountType == PlaylistType.M3U) Color(0xFF00E676) else Color(0xFF233044),
                    contentColor = if (selectedAccountType == PlaylistType.M3U) Color(0xFF0B0F17) else Color.White,
                    onClick = { selectedAccountType = PlaylistType.M3U }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (selectedAccountType == PlaylistType.XTREAM) {
                if (isCompact) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingsTextField(accountName, { accountName = it }, "Nombre (Opcional)", "ej. Mi IPTV VIP")
                        SettingsTextField(serverUrl, { serverUrl = it }, "URL del Servidor", "http://servidor.com:8080")
                        SettingsTextField(username, { username = it }, "Usuario", "Usuario", leadingIcon = Icons.Default.Person)
                        PasswordSettingsField(password, { password = it }, passwordVisible) { passwordVisible = !passwordVisible }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsTextField(
                                accountName, { accountName = it }, "Nombre (Opcional)", "ej. Mi IPTV VIP",
                                modifier = Modifier.weight(1f)
                            )
                            SettingsTextField(
                                serverUrl, { serverUrl = it }, "URL del Servidor", "http://servidor.com:8080",
                                modifier = Modifier.weight(1.4f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsTextField(
                                username, { username = it }, "Usuario", "Usuario",
                                leadingIcon = Icons.Default.Person,
                                modifier = Modifier.weight(1f)
                            )
                            PasswordSettingsField(
                                password, { password = it }, passwordVisible,
                                modifier = Modifier.weight(1f)
                            ) { passwordVisible = !passwordVisible }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                TVButton(
                    text = "Conectar y sincronizar",
                    icon = Icons.Default.Add,
                    backgroundColor = Color(0xFF00E676),
                    contentColor = Color(0xFF0B0F17),
                    onClick = {
                        viewModel.addXtreamPlaylist(accountName, serverUrl, username, password)
                        accountName = ""
                        serverUrl = ""
                        username = ""
                        password = ""
                    }
                )
            } else {
                if (isCompact) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingsTextField(accountName, { accountName = it }, "Nombre (Opcional)", "ej. Deportes M3U")
                        SettingsTextField(m3uUrl, { m3uUrl = it }, "URL M3U / M3U8", "https://servidor.com/lista.m3u")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingsTextField(
                            accountName, { accountName = it }, "Nombre (Opcional)", "ej. Deportes M3U",
                            modifier = Modifier.weight(1f)
                        )
                        SettingsTextField(
                            m3uUrl, { m3uUrl = it }, "URL M3U / M3U8", "https://servidor.com/lista.m3u",
                            modifier = Modifier.weight(2f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                TVButton(
                    text = "Cargar y sincronizar M3U",
                    icon = Icons.Default.Add,
                    backgroundColor = Color(0xFF00E676),
                    contentColor = Color(0xFF0B0F17),
                    onClick = {
                        viewModel.addM3uPlaylist(accountName, m3uUrl)
                        accountName = ""
                        m3uUrl = ""
                    }
                )
            }
        }

        // Loaded Playlists Card
        SettingsPanelCard(
            icon = Icons.AutoMirrored.Filled.PlaylistPlay,
            iconTint = Color(0xFF29B6F6),
            title = "Listas cargadas (${uiState.playlists.size})",
            subtitle = "${uiState.channelCount} canales disponibles en total"
        ) {
            if (uiState.playlists.isEmpty()) {
                Text(
                    text = "Aún no tienes listas cargadas. Agrega una cuenta arriba o genera un enlace automático en PlayList TV.",
                    color = Color(0xFF8FA0B8),
                    fontSize = 13.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    uiState.playlists.forEach { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF101725))
                                .border(1.dp, Color(0xFF253249), RoundedCornerShape(12.dp))
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${playlist.type} • ${playlist.channelCount} canales",
                                    color = Color(0xFF00E676),
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TVButton(
                                    text = "Sync",
                                    icon = Icons.Default.Refresh,
                                    backgroundColor = Color(0xFF233044),
                                    contentColor = Color.White,
                                    onClick = { viewModel.syncPlaylist(playlist.id) }
                                )
                                TVIconActionButton(
                                    icon = Icons.Default.Delete,
                                    contentDescription = "Eliminar",
                                    tint = Color(0xFFFF5252),
                                    onClick = {
                                        viewModel.deletePlaylist(playlist.id)
                                        runCatching { fallbackFocusRequester.requestFocus() }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoM3uSettingsPanel(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel
) {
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

    val statusText = when {
        premiumState.isGenerating -> "GENERANDO"
        premiumState.isChecking -> "VERIFICANDO"
        premiumState.currentUrl == null -> "SIN ENLACE"
        isExpired -> "EXPIRADO"
        else -> "ACTIVO"
    }
    val statusColor = when {
        premiumState.isGenerating || premiumState.isChecking -> Color(0xFF29B6F6)
        premiumState.currentUrl == null -> Color(0xFFA0AEC0)
        isExpired -> Color(0xFFFF5252)
        else -> Color(0xFF00E676)
    }

    SettingsPanelCard(
        icon = Icons.Default.AutoAwesome,
        iconTint = Color(0xFF00E676),
        title = "Generador automático M3U",
        subtitle = "Fuente: ${ListaPremiumClient.BASE_URL}",
        badgeText = statusText,
        badgeColor = statusColor
    ) {
        if (!premiumState.currentUrl.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0E1420))
                    .border(1.dp, Color(0xFF26334A), RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = premiumState.currentUrl,
                        color = Color(0xFF90CDF4),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = statusColor,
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
                            text = "${premiumState.channelCount} canales sincronizados",
                            color = Color(0xFF00E676),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        } else {
            Text(
                text = "Genera un enlace M3U temporal automáticamente y la app lo renovará cada vez que expire.",
                color = Color(0xFFCBD5E0),
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TVButton(
                text = when {
                    premiumState.isGenerating -> "Generando..."
                    premiumState.currentUrl == null -> "Generar y sincronizar"
                    else -> "Generar nuevo enlace"
                },
                icon = Icons.Default.AutoAwesome,
                backgroundColor = Color(0xFF00E676),
                contentColor = Color(0xFF0B0F17),
                onClick = {
                    if (!premiumState.isGenerating) viewModel.generateAndSyncPremiumM3u()
                }
            )

            if (premiumState.currentUrl != null) {
                TVButton(
                    text = "Verificar / Renovar",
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
                text = if (premiumState.autoRenewEnabled) "Auto-renovar: ON" else "Auto-renovar: OFF",
                icon = Icons.Default.Autorenew,
                backgroundColor = if (premiumState.autoRenewEnabled) Color(0xFF1A3A2B) else Color(0xFF2D3748),
                contentColor = if (premiumState.autoRenewEnabled) Color(0xFF00E676) else Color(0xFFCBD5E0),
                onClick = { viewModel.toggleAutoRenewPremiumM3u() }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServerSettingsPanel(
    uiState: SettingsUiState,
    isCompact: Boolean,
    viewModel: SettingsViewModel,
    fallbackFocusRequester: FocusRequester
) {
    var newPluginUrl by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsPanelCard(
            icon = Icons.Default.Dns,
            iconTint = Color(0xFF00E676),
            title = "Control remoto web",
            subtitle = "Administra listas y canales desde el navegador en el mismo Wi-Fi"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DIRECCIÓN LOCAL",
                        color = Color(0xFF8FA0B8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = uiState.remoteUrl,
                        color = Color(0xFF00E676),
                        fontSize = if (isCompact) 22.sp else 28.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!isCompact) {
                    ServerStatusBadge(isRunning = uiState.isServerRunning)
                }
            }

            if (isCompact) {
                Spacer(modifier = Modifier.height(8.dp))
                ServerStatusBadge(isRunning = uiState.isServerRunning)
            }

            Spacer(modifier = Modifier.height(16.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TVButton(
                    text = if (!uiState.isServerRunning) "Iniciar servidor" else "Detener servidor",
                    icon = if (!uiState.isServerRunning) Icons.Default.PlayArrow else Icons.Default.Stop,
                    backgroundColor = if (!uiState.isServerRunning) Color(0xFF00C853) else Color(0xFFD50000),
                    contentColor = Color.White,
                    onClick = {
                        if (!uiState.isServerRunning) viewModel.startServer() else viewModel.stopServer()
                    }
                )
                TVButton(
                    text = "Actualizar IP",
                    icon = Icons.Default.Refresh,
                    backgroundColor = Color(0xFF233044),
                    contentColor = Color.White,
                    onClick = { viewModel.loadSettings() }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF101725))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = null,
                    tint = Color(0xFF00E676),
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "1. Conecta tu celular o PC al mismo Wi-Fi.\n" +
                        "2. Abre ${uiState.remoteUrl} en el navegador.\n" +
                        "3. Sube listas M3U o cuentas Xtream en tiempo real.",
                    color = Color(0xFFCBD5E0),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp
                )
            }
        }

        // Custom Plugins Card
        SettingsPanelCard(
            icon = Icons.Default.Extension,
            iconTint = Color(0xFF29B6F6),
            title = "Plugins personalizados",
            subtitle = "Fuentes externas adicionales para sincronización"
        ) {
            if (isCompact) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsTextField(newPluginUrl, { newPluginUrl = it }, "URL de plugin", "http://servidor-plugin.com/api")
                    TVButton(
                        text = "Agregar plugin",
                        icon = Icons.Default.Add,
                        backgroundColor = Color(0xFF00E676),
                        contentColor = Color(0xFF0B0F17),
                        onClick = {
                            viewModel.addCustomPluginUrl(newPluginUrl)
                            newPluginUrl = ""
                        }
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsTextField(
                        newPluginUrl, { newPluginUrl = it }, "URL de plugin", "http://servidor-plugin.com/api",
                        modifier = Modifier.weight(1f)
                    )
                    TVButton(
                        text = "Agregar",
                        icon = Icons.Default.Add,
                        backgroundColor = Color(0xFF00E676),
                        contentColor = Color(0xFF0B0F17),
                        onClick = {
                            viewModel.addCustomPluginUrl(newPluginUrl)
                            newPluginUrl = ""
                        }
                    )
                }
            }

            if (uiState.serverConfig.customPluginUrls.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.serverConfig.customPluginUrls.forEach { url ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF101725))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = url,
                                color = Color.White,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            TVIconActionButton(
                                icon = Icons.Default.Delete,
                                contentDescription = "Eliminar Plugin",
                                tint = Color(0xFFFF5252),
                                onClick = {
                                    viewModel.removeCustomPluginUrl(url)
                                    runCatching { fallbackFocusRequester.requestFocus() }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdatesSettingsPanel(
    uiState: SettingsUiState,
    isCompact: Boolean,
    viewModel: SettingsViewModel
) {
    val uState = uiState.appUpdateState
    val isChecking = uState.status == AppUpdateStatus.CHECKING
    val isDownloading = uState.status == AppUpdateStatus.DOWNLOADING
    val isReadyToInstall = uState.status == AppUpdateStatus.READY_TO_INSTALL || !uState.downloadedApkPath.isNullOrBlank()

    val badgeText = when (uState.status) {
        AppUpdateStatus.CHECKING -> "BUSCANDO..."
        AppUpdateStatus.DOWNLOADING -> "DESCARGANDO ${(uState.downloadProgress * 100).toInt()}%"
        AppUpdateStatus.READY_TO_INSTALL -> "LISTA"
        AppUpdateStatus.UPDATE_AVAILABLE -> "DISPONIBLE"
        AppUpdateStatus.UP_TO_DATE -> "AL DÍA"
        AppUpdateStatus.ERROR -> "ERROR"
        AppUpdateStatus.IDLE -> "PÚBLICO"
    }
    val badgeColor = when (uState.status) {
        AppUpdateStatus.CHECKING, AppUpdateStatus.DOWNLOADING -> Color(0xFF29B6F6)
        AppUpdateStatus.READY_TO_INSTALL, AppUpdateStatus.UPDATE_AVAILABLE -> Color(0xFFFFD700)
        AppUpdateStatus.UP_TO_DATE, AppUpdateStatus.IDLE -> Color(0xFF00E676)
        AppUpdateStatus.ERROR -> Color(0xFFFF5252)
    }

    val lastCheckText = remember(uState.lastCheckedAtMillis) {
        formatLastCheck(uState.lastCheckedAtMillis)
    }

    SettingsPanelCard(
        icon = Icons.Default.SystemUpdate,
        iconTint = Color(0xFF29B6F6),
        title = "Actualizaciones automáticas",
        subtitle = "Repositorio público: ${uState.repo} (sin tokens)",
        badgeText = badgeText,
        badgeColor = badgeColor
    ) {
        // Side-by-side Version Comparison Cards
        if (isCompact) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                VersionStatBox(
                    label = "INSTALADA",
                    version = "v${uState.currentVersionName}",
                    detail = "build ${uState.currentVersionCode} • ${uState.currentCommitSha}",
                    accent = Color(0xFF00E676)
                )
                VersionStatBox(
                    label = "ÚLTIMA EN GITHUB",
                    version = uState.latestVersionName?.let { "v$it" } ?: "—",
                    detail = uState.latestCommitSha?.let { "commit $it" } ?: "Última revisión: $lastCheckText",
                    accent = Color(0xFF29B6F6)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VersionStatBox(
                    label = "INSTALADA",
                    version = "v${uState.currentVersionName}",
                    detail = "build ${uState.currentVersionCode} • ${uState.currentCommitSha}",
                    accent = Color(0xFF00E676),
                    modifier = Modifier.weight(1f)
                )
                VersionStatBox(
                    label = "ÚLTIMA EN GITHUB",
                    version = uState.latestVersionName?.let { "v$it" } ?: "—",
                    detail = uState.latestCommitSha?.let { "commit $it • rev. $lastCheckText" } ?: "Rev.: $lastCheckText",
                    accent = Color(0xFF29B6F6),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val detailMsg = uState.errorMessage ?: uState.statusMessage
        if (!detailMsg.isNullOrBlank() || isDownloading) {
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0E1420))
                    .border(1.dp, Color(0xFF26334A), RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!detailMsg.isNullOrBlank()) {
                        Text(
                            text = detailMsg,
                            color = if (uState.errorMessage != null) Color(0xFFFF8A80) else Color.White,
                            fontSize = 13.sp
                        )
                    }
                    if (!uState.latestCommitMessage.isNullOrBlank()) {
                        Text(
                            text = "Cambio reciente: ${uState.latestCommitMessage}",
                            color = Color(0xFF90CDF4),
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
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

        Spacer(modifier = Modifier.height(16.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TVButton(
                text = if (isChecking) "Buscando..." else "Buscar actualización",
                icon = Icons.Default.Refresh,
                backgroundColor = Color(0xFF29B6F6),
                contentColor = Color(0xFF0B0F17),
                onClick = {
                    if (!isChecking && !isDownloading) viewModel.checkForAppUpdates()
                }
            )

            if (uState.updateAvailable || isReadyToInstall || isDownloading) {
                TVButton(
                    text = when {
                        isDownloading -> "Descargando ${(uState.downloadProgress * 100).toInt()}%"
                        isReadyToInstall -> "Instalar ahora"
                        else -> "Actualizar ahora"
                    },
                    icon = Icons.Default.SystemUpdate,
                    backgroundColor = Color(0xFF00E676),
                    contentColor = Color(0xFF0B0F17),
                    onClick = {
                        if (!isDownloading) viewModel.downloadOrInstallAppUpdate()
                    }
                )
            }

            TVButton(
                text = if (uState.autoUpdateEnabled) "Auto-actualizar: ON" else "Auto-actualizar: OFF",
                icon = Icons.Default.Autorenew,
                backgroundColor = if (uState.autoUpdateEnabled) Color(0xFF1A3A2B) else Color(0xFF2D3748),
                contentColor = if (uState.autoUpdateEnabled) Color(0xFF00E676) else Color(0xFFCBD5E0),
                onClick = { viewModel.toggleAutoUpdate() }
            )
        }
    }
}

@Composable
private fun VersionStatBox(
    label: String,
    version: String,
    detail: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF101725))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = version,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = detail,
            color = Color(0xFF8FA0B8),
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingsPanelCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    badgeColor: Color = Color(0xFF00E676),
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF161F30)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFF26334A)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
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
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(iconTint.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            color = Color(0xFF8FA0B8),
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!badgeText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(badgeColor.copy(alpha = 0.15f))
                            .border(1.dp, badgeColor, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = badgeColor,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
private fun SettingsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        label = { Text(label, color = Color(0xFF8FA0B8), fontSize = 12.sp) },
        placeholder = { Text(placeholder, color = Color(0xFF5D6D84), fontSize = 13.sp) },
        leadingIcon = leadingIcon?.let {
            { Icon(it, contentDescription = null, tint = Color(0xFF8FA0B8)) }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF00E676),
            unfocusedBorderColor = Color(0xFF2C384E),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun PasswordSettingsField(
    value: String,
    onValueChange: (String) -> Unit,
    visible: Boolean,
    modifier: Modifier = Modifier,
    onToggleVisible: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        label = { Text("Contraseña", color = Color(0xFF8FA0B8), fontSize = 12.sp) },
        placeholder = { Text("Contraseña", color = Color(0xFF5D6D84), fontSize = 13.sp) },
        leadingIcon = {
            Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF8FA0B8))
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    imageVector = if (visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = if (visible) "Ocultar" else "Mostrar",
                    tint = Color(0xFF8FA0B8)
                )
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF00E676),
            unfocusedBorderColor = Color(0xFF2C384E),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        ),
        modifier = modifier.fillMaxWidth()
    )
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
            .size(38.dp)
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
            tint = if (isFocused) Color(0xFF0B0F17) else tint,
            modifier = Modifier.size(18.dp)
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
        targetValue = if (isFocused) 1.03f else 1.0f,
        animationSpec = tween(durationMillis = 120),
        label = "btnScale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    val activeBg = if (isFocused) Color(0xFF00E676) else backgroundColor
    val activeContent = if (isFocused) Color(0xFF0B0F17) else contentColor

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
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = activeContent,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = text,
                color = activeContent,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
