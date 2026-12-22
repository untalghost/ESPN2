package com.futboltv.espn.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.futboltv.espn.data.model.Channel
import com.futboltv.espn.data.model.FootballMatch
import com.futboltv.espn.data.model.MatchStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "football_matches")
data class FootballMatchEntity(
    @PrimaryKey val id: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeTeamLogo: String?,
    val awayTeamLogo: String?,
    val league: String,
    val matchTimeMillis: Long,
    val status: MatchStatus,
    val score: String?,
    val streamUrlsJson: String,
    val channelsJson: String,
    val description: String?
) {
    fun toDomain(): FootballMatch {
        val streams: List<String> = if (streamUrlsJson.isBlank() || streamUrlsJson == "[]") {
            emptyList()
        } else {
            try {
                sharedJson.decodeFromString(streamUrlsJson)
            } catch (e: Exception) {
                emptyList()
            }
        }
        val channelList: List<Channel> = if (channelsJson.isBlank() || channelsJson == "[]") {
            emptyList()
        } else {
            try {
                sharedJson.decodeFromString(channelsJson)
            } catch (e: Exception) {
                emptyList()
            }
        }

        return FootballMatch(
            id = id,
            homeTeam = homeTeam,
            awayTeam = awayTeam,
            homeTeamLogo = homeTeamLogo,
            awayTeamLogo = awayTeamLogo,
            league = league,
            matchTimeMillis = matchTimeMillis,
            status = status,
            score = score,
            channels = channelList,
            streamUrls = streams,
            description = description
        )
    }

    companion object {
        private val sharedJson = Json { ignoreUnknownKeys = true }

        fun fromDomain(match: FootballMatch): FootballMatchEntity = FootballMatchEntity(
            id = match.id,
            homeTeam = match.homeTeam,
            awayTeam = match.awayTeam,
            homeTeamLogo = match.homeTeamLogo,
            awayTeamLogo = match.awayTeamLogo,
            league = match.league,
            matchTimeMillis = match.matchTimeMillis,
            status = match.status,
            score = match.score,
            streamUrlsJson = if (match.streamUrls.isEmpty()) "[]" else sharedJson.encodeToString(match.streamUrls),
            channelsJson = if (match.channels.isEmpty()) "[]" else sharedJson.encodeToString(match.channels),
            description = match.description
        )
    }
}
