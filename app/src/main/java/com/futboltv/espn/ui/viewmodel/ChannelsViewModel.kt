package com.futboltv.espn.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.futboltv.espn.data.iptv.ChannelCategoryHelper
import com.futboltv.espn.data.model.Channel
import com.futboltv.espn.data.repository.IPTVRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChannelsUiState(
    val filteredChannels: List<Channel> = emptyList(),
    val categories: List<String> = listOf(ChannelCategoryHelper.CATEGORY_ALL, ChannelCategoryHelper.CATEGORY_FAVORITES),
    val categoryCounts: Map<String, Int> = emptyMap(),
    val selectedCategory: String = ChannelCategoryHelper.CATEGORY_ALL,
    val searchQuery: String = "",
    val selectedChannel: Channel? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMoreChannels: Boolean = false,
    val totalInSelectedCategory: Int = 0,
    val error: String? = null
)

class ChannelsViewModel(
    private val repository: IPTVRepository
) : ViewModel() {

    companion object {
        private const val PAGE_SIZE = 120
        private const val SEARCH_DEBOUNCE_MS = 250L
    }

    private val _uiState = MutableStateFlow(ChannelsUiState(isLoading = true))
    val uiState: StateFlow<ChannelsUiState> = _uiState.asStateFlow()

    private var pageLoadJob: Job? = null
    private var searchDebounceJob: Job? = null

    init {
        observeCategoryAggregates()
    }

    private fun observeCategoryAggregates() {
        viewModelScope.launch {
            combine(
                repository.getCategoryCountsFlow(),
                repository.getFavoriteCountFlow(),
                repository.getChannelCountFlow()
            ) { countsMap, favCount, totalCount ->
                Triple(countsMap, favCount, totalCount)
            }
                .catch { ex ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = ex.localizedMessage ?: "Error cargando categorías"
                        )
                    }
                }
                .collect { (countsMap, favCount, totalCount) ->
                    val orderedCategories = ChannelCategoryHelper.buildOrderedCategoriesFromCounts(countsMap)
                    val fullCounts = LinkedHashMap<String, Int>(countsMap.size + 2)
                    fullCounts[ChannelCategoryHelper.CATEGORY_ALL] = totalCount
                    fullCounts[ChannelCategoryHelper.CATEGORY_FAVORITES] = favCount
                    fullCounts.putAll(countsMap)

                    val currentCategory = _uiState.value.selectedCategory
                    val validCategory = if (currentCategory in orderedCategories) {
                        currentCategory
                    } else {
                        ChannelCategoryHelper.CATEGORY_ALL
                    }
                    val currentQuery = _uiState.value.searchQuery
                    val totalForCat = fullCounts[validCategory] ?: 0

                    _uiState.update { state ->
                        state.copy(
                            categories = orderedCategories,
                            categoryCounts = fullCounts,
                            selectedCategory = validCategory,
                            totalInSelectedCategory = if (currentQuery.isBlank()) totalForCat else state.totalInSelectedCategory,
                            error = null
                        )
                    }

                    loadInitialPage(validCategory, currentQuery, totalForCat)
                }
        }
    }

    private fun loadInitialPage(category: String, searchQuery: String, cachedCategoryTotal: Int) {
        pageLoadJob?.cancel()
        pageLoadJob = viewModelScope.launch {
            try {
                val trimmedQuery = searchQuery.trim()
                val totalMatching = if (trimmedQuery.isBlank()) {
                    cachedCategoryTotal
                } else {
                    repository.getChannelCountForCategory(category, trimmedQuery)
                }
                val firstPage = repository.getChannelsForCategoryPaged(
                    category = category,
                    limit = PAGE_SIZE,
                    offset = 0,
                    searchQuery = trimmedQuery
                )
                _uiState.update { state ->
                    if (state.selectedCategory != category || state.searchQuery.trim() != trimmedQuery) {
                        state
                    } else {
                        state.copy(
                            filteredChannels = firstPage,
                            isLoading = false,
                            isLoadingMore = false,
                            hasMoreChannels = firstPage.size < totalMatching,
                            totalInSelectedCategory = totalMatching
                        )
                    }
                }
            } catch (ex: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = ex.localizedMessage ?: "Error al cargar canales"
                    )
                }
            }
        }
    }

    fun selectCategory(category: String) {
        val current = _uiState.value
        if (current.selectedCategory == category && current.filteredChannels.isNotEmpty()) {
            return
        }
        val totalForCat = current.categoryCounts[category] ?: 0
        _uiState.update {
            it.copy(
                selectedCategory = category,
                totalInSelectedCategory = if (current.searchQuery.isBlank()) totalForCat else it.totalInSelectedCategory,
                isLoading = true
            )
        }
        loadInitialPage(category, current.searchQuery, totalForCat)
    }

    fun updateSearchQuery(query: String) {
        if (_uiState.value.searchQuery == query) return
        _uiState.update { it.copy(searchQuery = query, isLoading = true) }

        searchDebounceJob?.cancel()
        searchDebounceJob = viewModelScope.launch {
            if (query.isNotBlank()) {
                delay(SEARCH_DEBOUNCE_MS)
            }
            val state = _uiState.value
            val cachedTotal = state.categoryCounts[state.selectedCategory] ?: 0
            loadInitialPage(state.selectedCategory, query, cachedTotal)
        }
    }

    fun clearSearch() {
        searchDebounceJob?.cancel()
        val state = _uiState.value
        if (state.searchQuery.isEmpty()) return
        val cachedTotal = state.categoryCounts[state.selectedCategory] ?: 0
        _uiState.update {
            it.copy(
                searchQuery = "",
                totalInSelectedCategory = cachedTotal,
                isLoading = true
            )
        }
        loadInitialPage(state.selectedCategory, "", cachedTotal)
    }

    fun searchInAllCategories() {
        val state = _uiState.value
        val allCat = ChannelCategoryHelper.CATEGORY_ALL
        val cachedTotal = state.categoryCounts[allCat] ?: 0
        _uiState.update {
            it.copy(
                selectedCategory = allCat,
                isLoading = true
            )
        }
        loadInitialPage(allCat, state.searchQuery, cachedTotal)
    }

    fun loadMoreChannels() {
        val current = _uiState.value
        if (current.isLoading || current.isLoadingMore || !current.hasMoreChannels) return

        val category = current.selectedCategory
        val query = current.searchQuery.trim()
        val offset = current.filteredChannels.size

        _uiState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            try {
                val nextPage = repository.getChannelsForCategoryPaged(
                    category = category,
                    limit = PAGE_SIZE,
                    offset = offset,
                    searchQuery = query
                )
                _uiState.update { state ->
                    if (state.selectedCategory != category || state.searchQuery.trim() != query) {
                        state.copy(isLoadingMore = false)
                    } else {
                        val combined = (state.filteredChannels + nextPage).distinctBy { it.id }
                        state.copy(
                            filteredChannels = combined,
                            isLoadingMore = false,
                            hasMoreChannels = nextPage.size == PAGE_SIZE && combined.size < state.totalInSelectedCategory
                        )
                    }
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun toggleFavorite(channel: Channel) {
        val newFav = !channel.isFavorite
        _uiState.update { state ->
            val updatedList = if (state.selectedCategory == ChannelCategoryHelper.CATEGORY_FAVORITES && !newFav) {
                state.filteredChannels.filter { it.id != channel.id }
            } else {
                state.filteredChannels.map {
                    if (it.id == channel.id) it.copy(isFavorite = newFav) else it
                }
            }
            state.copy(filteredChannels = updatedList)
        }
        viewModelScope.launch {
            repository.toggleChannelFavorite(channel.id, newFav)
        }
    }

    fun selectChannel(channel: Channel?) {
        _uiState.update { it.copy(selectedChannel = channel) }
    }

    class Factory(
        private val repository: IPTVRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChannelsViewModel(repository) as T
        }
    }
}
