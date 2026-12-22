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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.futboltv.espn.data.iptv.premium.PremiumM3uAutoManager
import com.futboltv.espn.data.iptv.premium.PremiumM3uState
import com.futboltv.espn.ui.viewmodel.TVSection
import kotlinx.coroutines.delay

@Composable
fun TVSidebar(
    currentSection: TVSection,
    onSelectSection: (TVSection) -> Unit,
    isServerRunning: Boolean,
    serverUrl: String,
    appVersionName: String = "",
    hasUpdateAvailable: Boolean = false,
    premiumState: PremiumM3uState = PremiumM3uState(),
    onGenerateM3uClick: () -> Unit = {},
    activeNavFocusRequester: FocusRequester? = null,
    sidebarWidth: Dp = 216.dp,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(sidebarWidth)
                .background(Color(0xFF0B0F17))
                .padding(vertical = 20.dp, horizontal = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // App Header / Branding + Navigation
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFE50914)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "TV",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ESPN FÚTBOL",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (appVersionName.isNotBlank()) "v$appVersionName • IPTV" else "IPTV & Deportes",
                            color = Color(0xFF00E676),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SidebarNavItem(
                        title = "Partidos",
                        icon = Icons.Default.SportsSoccer,
                        isSelected = currentSection == TVSection.MATCHES,
                        onClick = { onSelectSection(TVSection.MATCHES) },
                        modifier = if (currentSection == TVSection.MATCHES && activeNavFocusRequester != null) {
                            Modifier.focusRequester(activeNavFocusRequester)
                        } else {
                            Modifier
                        }
                    )

                    SidebarNavItem(
                        title = "Canales",
                        icon = Icons.Default.LiveTv,
                        isSelected = currentSection == TVSection.CHANNELS,
                        onClick = { onSelectSection(TVSection.CHANNELS) },
                        modifier = if (currentSection == TVSection.CHANNELS && activeNavFocusRequester != null) {
                            Modifier.focusRequester(activeNavFocusRequester)
                        } else {
                            Modifier
                        }
                    )

                    SidebarNavItem(
                        title = "Ajustes",
                        icon = Icons.Default.Settings,
                        isSelected = currentSection == TVSection.SETTINGS,
                        showBadgeDot = hasUpdateAvailable,
                        onClick = { onSelectSection(TVSection.SETTINGS) },
                        modifier = if (currentSection == TVSection.SETTINGS && activeNavFocusRequester != null) {
                            Modifier.focusRequester(activeNavFocusRequester)
                        } else {
                            Modifier
                        }
                    )
                }
            }

            // Footer Actions
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SidebarGenerateM3uButton(
                    premiumState = premiumState,
                    onClick = onGenerateM3uClick
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF141C2B))
                        .border(1.dp, Color(0xFF202B40), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isServerRunning) Color(0xFF00E676) else Color(0xFFFF5252))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isServerRunning) "Web activo" else "Web detenido",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (isServerRunning) serverUrl else "Ajustes → Servidor",
                            color = Color(0xFF8FA0B8),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Subtle vertical divider
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(Color(0xFF1E283B))
        )
    }
}

@Composable
fun TVBottomBar(
    currentSection: TVSection,
    onSelectSection: (TVSection) -> Unit,
    hasUpdateAvailable: Boolean = false,
    premiumState: PremiumM3uState = PremiumM3uState(),
    onGenerateM3uClick: () -> Unit = {},
    activeNavFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0xFF1E283B))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0B0F17))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                title = "Partidos",
                icon = Icons.Default.SportsSoccer,
                isSelected = currentSection == TVSection.MATCHES,
                onClick = { onSelectSection(TVSection.MATCHES) },
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (currentSection == TVSection.MATCHES && activeNavFocusRequester != null) {
                            Modifier.focusRequester(activeNavFocusRequester)
                        } else {
                            Modifier
                        }
                    )
            )
            BottomNavItem(
                title = "Canales",
                icon = Icons.Default.LiveTv,
                isSelected = currentSection == TVSection.CHANNELS,
                onClick = { onSelectSection(TVSection.CHANNELS) },
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (currentSection == TVSection.CHANNELS && activeNavFocusRequester != null) {
                            Modifier.focusRequester(activeNavFocusRequester)
                        } else {
                            Modifier
                        }
                    )
            )
            BottomNavItem(
                title = if (premiumState.isGenerating) "Sync..." else "M3U",
                icon = Icons.Default.AutoAwesome,
                isSelected = false,
                isLoading = premiumState.isGenerating || premiumState.isChecking,
                accentColor = Color(0xFF00E676),
                onClick = {
                    if (!premiumState.isGenerating) onGenerateM3uClick()
                },
                modifier = Modifier.weight(1f)
            )
            BottomNavItem(
                title = "Ajustes",
                icon = Icons.Default.Settings,
                isSelected = currentSection == TVSection.SETTINGS,
                showBadgeDot = hasUpdateAvailable,
                onClick = { onSelectSection(TVSection.SETTINGS) },
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (currentSection == TVSection.SETTINGS && activeNavFocusRequester != null) {
                            Modifier.focusRequester(activeNavFocusRequester)
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBadgeDot: Boolean = false,
    isLoading: Boolean = false,
    accentColor: Color = Color(0xFF00E676)
) {
    var isFocused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = when {
        isFocused -> Color(0xFF00E676)
        isSelected -> Color(0xFF1D293D)
        else -> Color.Transparent
    }
    val contentColor = when {
        isFocused -> Color(0xFF0B0F17)
        isSelected -> accentColor
        else -> Color(0xFFA0AEC0)
    }

    Column(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = contentColor,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (showBadgeDot) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(Color(0xFFFFD700))
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = title,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SidebarGenerateM3uButton(
    premiumState: PremiumM3uState,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(premiumState.expiresAtMillis, premiumState.currentUrl) {
        if (premiumState.currentUrl != null && premiumState.expiresAtMillis > 0L) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(15_000L)
            }
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.03f else 1.0f,
        animationSpec = tween(durationMillis = 150),
        label = "genM3uScale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = if (isFocused) Color(0xFF00E676) else Color(0xFF162436)
    val titleColor = if (isFocused) Color(0xFF0B0F17) else Color.White
    val subtitleColor = if (isFocused) Color(0xFF0B0F17).copy(alpha = 0.8f) else Color(0xFF00E676)

    val subtitle = when {
        premiumState.isGenerating -> "Sincronizando..."
        premiumState.isChecking -> "Verificando..."
        premiumState.currentUrl != null && premiumState.expiresAtMillis > 0L -> {
            val remaining = PremiumM3uAutoManager.formatRemainingTime(premiumState.expiresAtMillis, nowMillis)
            if (remaining == "Expirado") "Renovando..." else "Activo • $remaining"
        }
        else -> "Auto-Sync M3U"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(
                border = if (isFocused) {
                    BorderStroke(2.dp, Color.White)
                } else {
                    BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.4f))
                },
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (!premiumState.isGenerating) onClick()
                }
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (premiumState.isGenerating || premiumState.isChecking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = if (isFocused) Color(0xFF0B0F17) else Color(0xFF00E676),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Generar M3U",
                    tint = if (isFocused) Color(0xFF0B0F17) else Color(0xFF00E676),
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (premiumState.isGenerating) "Generando..." else "Generar M3U",
                    color = titleColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = subtitleColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SidebarNavItem(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBadgeDot: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.03f else 1.0f,
        animationSpec = tween(durationMillis = 130),
        label = "navScale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = when {
        isFocused -> Color(0xFF00E676)
        isSelected -> Color(0xFF1D293D)
        else -> Color.Transparent
    }
    val contentColor = when {
        isFocused -> Color(0xFF0B0F17)
        isSelected -> Color(0xFF00E676)
        else -> Color(0xFFCBD5E0)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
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
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = contentColor,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    color = contentColor,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showBadgeDot) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isFocused) Color(0xFF0B0F17) else Color(0xFFFFD700))
                )
            }
        }
    }
}
