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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.futboltv.espn.data.model.FootballMatch
import com.futboltv.espn.data.model.MatchStatus
import com.futboltv.espn.ui.tv.components.MatchCard
import com.futboltv.espn.ui.tv.components.SearchBarTV
import com.futboltv.espn.ui.viewmodel.MatchFilter
import com.futboltv.espn.ui.viewmodel.MatchViewModel
import kotlinx.coroutines.delay

@Composable
fun MatchesScreen(
    viewModel: MatchViewModel,
    onMatchClick: (FootballMatch) -> Unit,
    modifier: Modifier = Modifier,
    isPlayerOpen: Boolean = false,
    fallbackFocusRequester: FocusRequester? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    var lastSelectedMatchId by rememberSaveable { mutableStateOf<String?>(null) }
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val firstFilterFocusRequester = remember { FocusRequester() }
    val gridState = rememberLazyGridState()
    var wasPlayerOpen by remember { mutableStateOf(isPlayerOpen) }

    LaunchedEffect(isPlayerOpen) {
        if (wasPlayerOpen && !isPlayerOpen) {
            delay(50)
            val restored = lastSelectedMatchId?.let { matchId ->
                runCatching { focusRequesters[matchId]?.requestFocus() }.isSuccess
            } ?: false
            if (!restored) {
                runCatching { (fallbackFocusRequester ?: firstFilterFocusRequester).requestFocus() }
            }
        }
        wasPlayerOpen = isPlayerOpen
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101622))
            .padding(24.dp)
    ) {
        // Screen Title Header + Search Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.SportsSoccer,
                        contentDescription = null,
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "PARTIDOS DE FÚTBOL EN VIVO",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                val liveCount = uiState.matches.count { it.status == MatchStatus.LIVE }
                Text(
                    text = "$liveCount partidos transmitiéndose ahora mismo en alta definición",
                    color = Color(0xFFA0AEC0),
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            SearchBarTV(
                query = uiState.searchQuery,
                onQueryChange = { viewModel.updateSearchQuery(it) },
                onClear = { viewModel.clearSearch() },
                placeholder = "Buscar equipo o liga...",
                modifier = Modifier.width(320.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Filter Bar (Chips)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MatchFilter.entries.forEachIndexed { index, filter ->
                FilterChipTV(
                    label = filter.label,
                    isSelected = uiState.selectedFilter == filter,
                    onClick = { viewModel.setFilter(filter) },
                    modifier = if (index == 0) Modifier.focusRequester(firstFilterFocusRequester) else Modifier
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Matches Grid
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFF00E676))
            }
        } else if (uiState.filteredMatches.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.SportsSoccer,
                        contentDescription = null,
                        tint = Color(0xFF4A5568),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No hay partidos disponibles para esta categoría",
                        color = Color(0xFFA0AEC0),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = uiState.filteredMatches,
                    key = { it.id },
                    contentType = { "match" }
                ) { match ->
                    val itemFocusRequester = remember(match.id) {
                        focusRequesters.getOrPut(match.id) { FocusRequester() }
                    }
                    androidx.compose.runtime.DisposableEffect(match.id) {
                        onDispose {
                            if (lastSelectedMatchId != match.id) {
                                focusRequesters.remove(match.id)
                            }
                        }
                    }
                    MatchCard(
                        match = match,
                        onClick = {
                            lastSelectedMatchId = match.id
                            onMatchClick(match)
                        },
                        modifier = Modifier.focusRequester(itemFocusRequester)
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipTV(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 150),
        label = "chipScale"
    )

    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = when {
        isFocused -> Color(0xFF00E676)
        isSelected -> Color(0xFFE50914)
        else -> Color(0xFF1E2638)
    }

    val textColor = when {
        isFocused -> Color(0xFF0F141E)
        isSelected -> Color.White
        else -> Color(0xFFCBD5E0)
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(
                border = if (isFocused) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, Color(0xFF2C364C)),
                shape = RoundedCornerShape(20.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium
        )
    }
}
