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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextAlign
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101622))
    ) {
        val columns = when {
            maxWidth >= 1050.dp -> 4
            maxWidth >= 700.dp -> 3
            maxWidth >= 420.dp -> 2
            else -> 1
        }
        val horizontalPadding = if (maxWidth >= 700.dp) 24.dp else 16.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding, vertical = 14.dp)
        ) {
            // Search Bar Only (compact header so channels get maximum screen space)
            SearchBarTV(
                query = uiState.searchQuery,
                onQueryChange = { viewModel.updateSearchQuery(it) },
                onClear = { viewModel.clearSearch() },
                placeholder = "Buscar canal o torneo...",
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Categories Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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

            Spacer(modifier = Modifier.height(16.dp))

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
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (uiState.searchQuery.isNotBlank()) {
                                "No se encontraron canales para \"${uiState.searchQuery.trim()}\""
                            } else {
                                "No se encontraron canales en esta categoría"
                            },
                            color = Color(0xFFA0AEC0),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                        if (uiState.searchQuery.isNotBlank() &&
                            uiState.selectedCategory != ChannelCategoryHelper.CATEGORY_ALL
                        ) {
                            Spacer(modifier = Modifier.height(14.dp))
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
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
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
                        item(span = { GridItemSpan(columns) }, contentType = "loading") {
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
        targetValue = if (isFocused) 1.04f else 1.0f,
        animationSpec = tween(durationMillis = 120),
        label = "categoryScale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    val bgColor = when {
        isFocused -> Color(0xFF00E676)
        isSelected -> Color(0xFF23324B)
        else -> Color(0xFF1B2232)
    }
    val textColor = when {
        isFocused -> Color(0xFF0B0F17)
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
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(
            text = title,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
