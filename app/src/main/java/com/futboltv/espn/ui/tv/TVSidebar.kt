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
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.LiveTv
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
    premiumState: PremiumM3uState = PremiumM3uState(),
    onGenerateM3uClick: () -> Unit = {},
    activeNavFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(280.dp)
            .background(Color(0xFF0F141E))
            .padding(vertical = 24.dp, horizontal = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // App Header / Branding
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE50914)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "TV",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "ESPN FÚTBOL",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "IPTV & Streamer",
                        color = Color(0xFF00E676),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Navigation Items
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    title = "Canales de Fútbol",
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
                    title = "Servidor Web & Config",
                    icon = Icons.Default.Dns,
                    isSelected = currentSection == TVSection.SETTINGS,
                    onClick = { onSelectSection(TVSection.SETTINGS) },
                    modifier = if (currentSection == TVSection.SETTINGS && activeNavFocusRequester != null) {
                        Modifier.focusRequester(activeNavFocusRequester)
                    } else {
                        Modifier
                    }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Quick M3U Link Generator Button
            SidebarGenerateM3uButton(
                premiumState = premiumState,
                onClick = onGenerateM3uClick
            )

            // Server Quick Status Card at Footer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF181F2E))
                    .padding(12.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isServerRunning) Color(0xFF00E676) else Color(0xFFFF3D00))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isServerRunning) "Servidor Web Activo" else "Servidor Inactivo",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isServerRunning) serverUrl else "Configura en ajustes",
                        color = Color(0xFFA0AEC0),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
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
        targetValue = if (isFocused) 1.04f else 1.0f,
        animationSpec = tween(durationMillis = 150),
        label = "genM3uScale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = if (isFocused) Color(0xFF00E676) else Color(0xFF1A293D)
    val titleColor = if (isFocused) Color(0xFF0F141E) else Color.White
    val subtitleColor = if (isFocused) Color(0xFF0F141E).copy(alpha = 0.85f) else Color(0xFF00E676)

    val subtitle = when {
        premiumState.isGenerating -> "Sincronizando canales..."
        premiumState.isChecking -> "Verificando enlace..."
        premiumState.currentUrl != null && premiumState.expiresAtMillis > 0L -> {
            val remaining = PremiumM3uAutoManager.formatRemainingTime(premiumState.expiresAtMillis, nowMillis)
            if (remaining == "Expirado") "Expirado • Renovando..." else "Activo • $remaining"
        }
        else -> "PlayList TV • Auto-Sync"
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
                border = if (isFocused) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.45f)),
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (!premiumState.isGenerating) {
                        onClick()
                    }
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (premiumState.isGenerating || premiumState.isChecking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = if (isFocused) Color(0xFF0F141E) else Color(0xFF00E676),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Generar Enlace M3U",
                    tint = if (isFocused) Color(0xFF0F141E) else Color(0xFF00E676),
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = if (premiumState.isGenerating) "Generando M3U..." else "Generar Enlace M3U",
                    color = titleColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = subtitleColor,
                    fontSize = 11.sp,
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
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.04f else 1.0f,
        animationSpec = tween(durationMillis = 150),
        label = "navScale"
    )

    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = when {
        isFocused -> Color(0xFF00E676)
        isSelected -> Color(0xFF233044)
        else -> Color.Transparent
    }

    val contentColor = when {
        isFocused -> Color(0xFF0F141E)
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
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                color = contentColor,
                fontSize = 15.sp,
                fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
