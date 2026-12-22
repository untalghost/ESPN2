package com.futboltv.espn.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.futboltv.espn.data.model.FootballMatch
import com.futboltv.espn.data.model.MatchStatus
import com.futboltv.espn.data.repository.IPTVRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MatchFilter(val label: String) {
    ALL("Todos los Partidos"),
    LIVE("EN VIVO"),
    UPCOMING("Próximos"),
    FINISHED("Finalizados")
}

data class MatchUiState(
    val matches: List<FootballMatch> = emptyList(),
    val filteredMatches: List<FootballMatch> = emptyList(),
    val selectedFilter: MatchFilter = MatchFilter.ALL,
    val searchQuery: String = "",
    val selectedMatch: FootballMatch? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

class MatchViewModel(
    private val repository: IPTVRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MatchUiState(isLoading = true))
    val uiState: StateFlow<MatchUiState> = _uiState.asStateFlow()

    init {
        observeMatches()
    }

    fun observeMatches() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.getAllMatchesFlow()
                .catch { ex ->
                    _uiState.update { it.copy(isLoading = false, error = ex.localizedMessage ?: "Error loading matches") }
                }
                .collect { matchesList ->
                    _uiState.update { currentState ->
                        val filtered = applyFilter(matchesList, currentState.selectedFilter, currentState.searchQuery)
                        currentState.copy(
                            matches = matchesList,
                            filteredMatches = filtered,
                            isLoading = false,
                            error = null
                        )
                    }
                }
        }
    }

    fun setFilter(filter: MatchFilter) {
        _uiState.update { currentState ->
            val filtered = applyFilter(currentState.matches, filter, currentState.searchQuery)
            currentState.copy(
                selectedFilter = filter,
                filteredMatches = filtered
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { currentState ->
            val filtered = applyFilter(currentState.matches, currentState.selectedFilter, query)
            currentState.copy(
                searchQuery = query,
                filteredMatches = filtered
            )
        }
    }

    fun clearSearch() {
        updateSearchQuery("")
    }

    fun selectMatch(match: FootballMatch?) {
        _uiState.update { it.copy(selectedMatch = match) }
    }

    private fun applyFilter(list: List<FootballMatch>, filter: MatchFilter, searchQuery: String): List<FootballMatch> {
        val statusFiltered = when (filter) {
            MatchFilter.ALL -> list
            MatchFilter.LIVE -> list.filter { it.status == MatchStatus.LIVE }
            MatchFilter.UPCOMING -> list.filter { it.status == MatchStatus.UPCOMING }
            MatchFilter.FINISHED -> list.filter { it.status == MatchStatus.FINISHED }
        }
        val query = searchQuery.trim()
        if (query.isEmpty()) return statusFiltered
        return statusFiltered.filter { match ->
            match.homeTeam.contains(query, ignoreCase = true) ||
                match.awayTeam.contains(query, ignoreCase = true) ||
                match.league.contains(query, ignoreCase = true) ||
                (match.description?.contains(query, ignoreCase = true) == true)
        }
    }

    class Factory(
        private val repository: IPTVRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MatchViewModel(repository) as T
        }
    }
}
