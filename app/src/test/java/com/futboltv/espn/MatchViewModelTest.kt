package com.futboltv.espn

import com.futboltv.espn.data.model.FootballMatch
import com.futboltv.espn.data.model.MatchStatus
import com.futboltv.espn.ui.viewmodel.MatchFilter
import com.futboltv.espn.ui.viewmodel.MatchUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class MatchViewModelTest {

    @Test
    fun testMatchFilterState() {
        val now = System.currentTimeMillis()
        val m1 = FootballMatch(id = "1", homeTeam = "Real Madrid", awayTeam = "Barcelona", matchTimeMillis = now, status = MatchStatus.LIVE)
        val m2 = FootballMatch(id = "2", homeTeam = "Man City", awayTeam = "Arsenal", matchTimeMillis = now + 1000, status = MatchStatus.UPCOMING)
        val m3 = FootballMatch(id = "3", homeTeam = "Argentina", awayTeam = "Brasil", matchTimeMillis = now - 1000, status = MatchStatus.FINISHED)

        val allMatches = listOf(m1, m2, m3)

        val state = MatchUiState(
            matches = allMatches,
            filteredMatches = allMatches,
            selectedFilter = MatchFilter.ALL
        )

        assertEquals(3, state.filteredMatches.size)

        // Filter Live
        val liveState = state.copy(
            selectedFilter = MatchFilter.LIVE,
            filteredMatches = allMatches.filter { it.status == MatchStatus.LIVE }
        )
        assertEquals(1, liveState.filteredMatches.size)
        assertEquals("Real Madrid", liveState.filteredMatches.first().homeTeam)

        // Filter Upcoming
        val upcomingState = state.copy(
            selectedFilter = MatchFilter.UPCOMING,
            filteredMatches = allMatches.filter { it.status == MatchStatus.UPCOMING }
        )
        assertEquals(1, upcomingState.filteredMatches.size)
        assertEquals("Man City", upcomingState.filteredMatches.first().homeTeam)
    }
}
