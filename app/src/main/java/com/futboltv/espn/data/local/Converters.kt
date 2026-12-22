package com.futboltv.espn.data.local

import androidx.room.TypeConverter
import com.futboltv.espn.data.model.MatchStatus
import com.futboltv.espn.data.model.PlaylistType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromPlaylistType(type: PlaylistType): String = type.name

    @TypeConverter
    fun toPlaylistType(value: String): PlaylistType = try {
        PlaylistType.valueOf(value)
    } catch (e: Exception) {
        PlaylistType.M3U
    }

    @TypeConverter
    fun fromMatchStatus(status: MatchStatus): String = status.name

    @TypeConverter
    fun toMatchStatus(value: String): MatchStatus = try {
        MatchStatus.valueOf(value)
    } catch (e: Exception) {
        MatchStatus.UPCOMING
    }

    @TypeConverter
    fun fromStringList(list: List<String>): String = json.encodeToString(list)

    @TypeConverter
    fun toStringList(value: String): List<String> = try {
        if (value.isBlank()) emptyList() else json.decodeFromString(value)
    } catch (e: Exception) {
        emptyList()
    }

    @TypeConverter
    fun fromStringMap(map: Map<String, String>): String = json.encodeToString(map)

    @TypeConverter
    fun toStringMap(value: String): Map<String, String> = try {
        if (value.isBlank()) emptyMap() else json.decodeFromString(value)
    } catch (e: Exception) {
        emptyMap()
    }
}
