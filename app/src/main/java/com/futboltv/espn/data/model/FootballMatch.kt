package com.futboltv.espn.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class MatchStatus {
    UPCOMING,
    LIVE,
    FINISHED
}

@Serializable
data class FootballMatch(
    val id: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeTeamLogo: String? = null,
    val awayTeamLogo: String? = null,
    val league: String = "Football",
    val matchTimeMillis: Long,
    val status: MatchStatus = MatchStatus.UPCOMING,
    val score: String? = null,
    val channels: List<Channel> = emptyList(),
    val streamUrls: List<String> = emptyList(),
    val description: String? = null
)
