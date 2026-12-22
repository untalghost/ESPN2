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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import com.futboltv.espn.data.iptv.ChannelCategoryHelper
import com.futboltv.espn.data.model.Channel
import com.futboltv.espn.ui.tv.components.ChannelCard
import com.futboltv.espn.ui.tv.components.SearchBarTV
import com.futboltv.espn.ui.viewmodel.ChannelsViewModel
import kotlinx.coroutines.delay

@Composable
fun ChannelsScreen(
    viewModel: ChannelsViewModel,
    onChannelClick: (Channel) -> Unit,
    modifier: Modifier = Modifier,
    isPlayerOpen: Boolean = false,
    fallbackFocusRequester: FocusRequester? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    var lastSelectedChannelId by rememberSaveable { mutableStateOf<String?>(null) }
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val firstCategoryFocusRequester = remember { FocusRequester() }
    val gridState = rememberLazyGridState()
    var wasPlayerOpen by remember { mutableStateOf(isPlayerOpen) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val totalItems = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 15
        }
    }

    LaunchedEffect(shouldLoadMore, uiState.hasMoreChannels, uiState.isLoadingMore) {
        if (shouldLoadMore && uiState.hasMoreChannels && !uiState.isLoadingMore) {
            viewModel.loadMoreChannels()
        }
    }

    LaunchedEffect(isPlayerOpen) {
        if (wasPlayerOpen && !isPlayerOpen) {
            delay(50)
            val restored = lastSelectedChannelId?.let { channelId ->
                runCatching { focusRequesters[channelId]?.requestFocus() }.isSuccess
            } ?: false
            if (!restored) {
                runCatching { (fallbackFocusRequester ?: firstCategoryFocusRequester).requestFocus() }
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
        // Title Header + Search Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = null,
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "CANALES DE FÚTBOL & DEPORTES",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                val subtitleText = if (uiState.searchQuery.isNotBlank()) {
                    "${uiState.totalInSelectedCategory} resultados para \"${uiState.searchQuery.trim()}\" en ${uiState.selectedCategory}"
                } else {
                    "${uiState.totalInSelectedCategory} canales en ${uiState.selectedCategory}"
                }
                Text(
                    text = subtitleText,
                    color = Color(0xFFA0AEC0),
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            SearchBarTV(
                query = uiState.searchQuery,
                onQueryChange = { viewModel.updateSearchQuery(it) },
                onClear = { viewModel.clearSearch() },
                placeholder = "Buscar canal o torneo...",
                modifier = Modifier.width(340.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Categories Row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(
                items = uiState.categories,
                key = { _, category -> category }
            ) { index, category ->
                val count = uiState.categoryCounts[category]
                val label = if (count != null) "$category ($count)" else category
                CategoryTabTV(
                    title = label,
                    isSelected = uiState.selectedCategory == category,
                    onClick = { viewModel.selectCategory(category) },
                    modifier = if (index == 0) Modifier.focusRequester(firstCategoryFocusRequester) else Modifier
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Channels Grid
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFF00E676))
            }
        } else if (uiState.filteredChannels.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = null,
                        tint = Color(0xFF4A5568),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (uiState.searchQuery.isNotBlank()) {
                            "No se encontraron canales para \"${uiState.searchQuery.trim()}\""
                        } else {
                            "No se encontraron canales en esta categoría"
                        },
                        color = Color(0xFFA0AEC0),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (uiState.searchQuery.isNotBlank() &&
                        uiState.selectedCategory != ChannelCategoryHelper.CATEGORY_ALL
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        CategoryTabTV(
                            title = "Buscar en Todos los canales",
                            isSelected = true,
                            onClick = { viewModel.searchInAllCategories() }
                        )
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = uiState.filteredChannels,
                    key = { it.id },
                    contentType = { "channel" }
                ) { channel ->
                    val itemFocusRequester = remember(channel.id) {
                        focusRequesters.getOrPut(channel.id) { FocusRequester() }
                    }
                    DisposableEffect(channel.id) {
                        onDispose {
                            if (lastSelectedChannelId != channel.id) {
                                focusRequesters.remove(channel.id)
                            }
                        }
                    }
                    ChannelCard(
                        channel = channel,
                        onClick = {
                            lastSelectedChannelId = channel.id
                            onChannelClick(channel)
                        },
                        onToggleFavorite = { viewModel.toggleFavorite(channel) },
                        modifier = Modifier.focusRequester(itemFocusRequester)
                    )
                }

                if (uiState.isLoadingMore) {
                    item(span = { GridItemSpan(3) }, contentType = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color(0xFF00E676),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTabTV(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 120),
        label = "categoryScale"
    )

    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = when {
        isFocused -> Color(0xFF00E676)
        isSelected -> Color(0xFF2B3A55)
        else -> Color(0xFF1B2232)
    }

    val textColor = when {
        isFocused -> Color(0xFF0F141E)
        isSelected -> Color(0xFF00E676)
        else -> Color(0xFFCBD5E0)
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
                border = if (isFocused) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, Color(0xFF2C364C)),
                shape = RoundedCornerShape(16.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Text(
            text = title,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium
        )
    }
}
