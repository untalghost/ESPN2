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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsSoccer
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
import androidx.compose.ui.text.style.TextOverflow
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101622))
    ) {
        val isWide = maxWidth >= 680.dp
        val columns = when {
            maxWidth >= 1040.dp -> 3
            maxWidth >= 540.dp -> 2
            else -> 1
        }
        val horizontalPadding = if (isWide) 24.dp else 16.dp
        val liveCount = uiState.matches.count { it.status == MatchStatus.LIVE }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding, vertical = 16.dp)
        ) {
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MatchesTitleBlock(
                        liveCount = liveCount,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    SearchBarTV(
                        query = uiState.searchQuery,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        onClear = { viewModel.clearSearch() },
                        placeholder = "Buscar equipo o liga...",
                        modifier = Modifier.width(290.dp)
                    )
                }
            } else {
                MatchesTitleBlock(
                    liveCount = liveCount,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                SearchBarTV(
                    query = uiState.searchQuery,
                    onQueryChange = { viewModel.updateSearchQuery(it) },
                    onClear = { viewModel.clearSearch() },
                    placeholder = "Buscar equipo o liga...",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Scrollable Filter Chips
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(MatchFilter.entries) { index, filter ->
                    FilterChipTV(
                        label = filter.label,
                        isSelected = uiState.selectedFilter == filter,
                        onClick = { viewModel.setFilter(filter) },
                        modifier = if (index == 0) Modifier.focusRequester(firstFilterFocusRequester) else Modifier
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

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
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No hay partidos disponibles en esta categoría",
                            color = Color(0xFFA0AEC0),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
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
                        DisposableEffect(match.id) {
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
}

@Composable
private fun MatchesTitleBlock(
    liveCount: Int,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.SportsSoccer,
                contentDescription = null,
                tint = Color(0xFF00E676),
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "PARTIDOS EN VIVO",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "$liveCount en vivo ahora",
            color = Color(0xFF8FA0B8),
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
        targetValue = if (isFocused) 1.04f else 1.0f,
        animationSpec = tween(durationMillis = 120),
        label = "chipScale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = when {
        isFocused -> Color(0xFF00E676)
        isSelected -> Color(0xFFE50914)
        else -> Color(0xFF1B2334)
    }
    val textColor = when {
        isFocused -> Color(0xFF0B0F17)
        isSelected -> Color.White
        else -> Color(0xFFCBD5E0)
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(
                border = if (isFocused) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, Color(0xFF2C364C)),
                shape = RoundedCornerShape(18.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
