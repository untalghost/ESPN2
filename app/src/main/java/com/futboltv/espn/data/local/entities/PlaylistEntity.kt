package com.futboltv.espn.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.futboltv.espn.data.model.Playlist
import com.futboltv.espn.data.model.PlaylistType

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: PlaylistType,
    val url: String?,
    val xtreamServerUrl: String?,
    val xtreamUsername: String?,
    val xtreamPassword: String?,
    val rawContent: String?,
    val createdAt: Long,
    val lastUpdated: Long,
    val channelCount: Int,
    val isActive: Boolean
) {
    fun toDomain(): Playlist = Playlist(
        id = id,
        name = name,
        type = type,
        url = url,
        xtreamServerUrl = xtreamServerUrl,
        xtreamUsername = xtreamUsername,
        xtreamPassword = xtreamPassword,
        rawContent = rawContent,
        createdAt = createdAt,
        lastUpdated = lastUpdated,
        channelCount = channelCount,
        isActive = isActive
    )

    companion object {
        fun fromDomain(playlist: Playlist): PlaylistEntity = PlaylistEntity(
            id = playlist.id,
            name = playlist.name,
            type = playlist.type,
            url = playlist.url,
            xtreamServerUrl = playlist.xtreamServerUrl,
            xtreamUsername = playlist.xtreamUsername,
            xtreamPassword = playlist.xtreamPassword,
            rawContent = playlist.rawContent,
            createdAt = playlist.createdAt,
            lastUpdated = playlist.lastUpdated,
            channelCount = playlist.channelCount,
            isActive = playlist.isActive
        )
    }
}
