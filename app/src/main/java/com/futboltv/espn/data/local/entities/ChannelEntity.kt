package com.futboltv.espn.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.futboltv.espn.data.model.Channel
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(
    tableName = "channels",
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["category"]),
        Index(value = ["isFavorite"]),
        Index(value = ["orderIndex"])
    ]
)
data class ChannelEntity(
    @PrimaryKey val id: String,
    val playlistId: String,
    val name: String,
    val logoUrl: String?,
    val groupTitle: String?,
    val tvgId: String?,
    val tvgName: String?,
    val streamUrl: String,
    val backupUrlsJson: String,
    val headersJson: String,
    val userAgent: String?,
    val referer: String?,
    val isFavorite: Boolean,
    val orderIndex: Int,
    val isFootballChannel: Boolean,
    val category: String = ""
) {
    fun toDomain(): Channel {
        val backupList: List<String> = if (backupUrlsJson.isBlank() || backupUrlsJson == "[]") {
            emptyList()
        } else {
            try {
                sharedJson.decodeFromString(backupUrlsJson)
            } catch (e: Exception) {
                emptyList()
            }
        }
        val headersMap: Map<String, String> = if (headersJson.isBlank() || headersJson == "{}") {
            emptyMap()
        } else {
            try {
                sharedJson.decodeFromString(headersJson)
            } catch (e: Exception) {
                emptyMap()
            }
        }

        return Channel(
            id = id,
            playlistId = playlistId,
            name = name,
            logoUrl = logoUrl,
            groupTitle = groupTitle,
            tvgId = tvgId,
            tvgName = tvgName,
            streamUrl = streamUrl,
            backupUrls = backupList,
            headers = headersMap,
            userAgent = userAgent,
            referer = referer,
            isFavorite = isFavorite,
            orderIndex = orderIndex,
            isFootballChannel = isFootballChannel,
            category = category
        )
    }

    companion object {
        private val sharedJson = Json { ignoreUnknownKeys = true }

        fun fromDomain(channel: Channel): ChannelEntity = ChannelEntity(
            id = channel.id,
            playlistId = channel.playlistId,
            name = channel.name,
            logoUrl = channel.logoUrl,
            groupTitle = channel.groupTitle,
            tvgId = channel.tvgId,
            tvgName = channel.tvgName,
            streamUrl = channel.streamUrl,
            backupUrlsJson = if (channel.backupUrls.isEmpty()) "[]" else sharedJson.encodeToString(channel.backupUrls),
            headersJson = if (channel.headers.isEmpty()) "{}" else sharedJson.encodeToString(channel.headers),
            userAgent = channel.userAgent,
            referer = channel.referer,
            isFavorite = channel.isFavorite,
            orderIndex = channel.orderIndex,
            isFootballChannel = channel.isFootballChannel,
            category = channel.category
        )
    }
}
