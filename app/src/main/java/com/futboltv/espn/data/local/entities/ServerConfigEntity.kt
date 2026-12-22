package com.futboltv.espn.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.futboltv.espn.data.model.ServerConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "server_configs")
data class ServerConfigEntity(
    @PrimaryKey val id: Int = 1,
    val port: Int,
    val isServerEnabled: Boolean,
    val customPluginUrlsJson: String,
    val defaultPlaylistId: String?,
    val accessPin: String?
) {
    fun toDomain(json: Json = Json { ignoreUnknownKeys = true }): ServerConfig {
        val pluginUrls: List<String> = try {
            if (customPluginUrlsJson.isBlank()) emptyList() else json.decodeFromString(customPluginUrlsJson)
        } catch (e: Exception) {
            emptyList()
        }

        return ServerConfig(
            port = port,
            isServerEnabled = isServerEnabled,
            customPluginUrls = pluginUrls,
            defaultPlaylistId = defaultPlaylistId,
            accessPin = accessPin
        )
    }

    companion object {
        fun fromDomain(
            config: ServerConfig,
            json: Json = Json { ignoreUnknownKeys = true }
        ): ServerConfigEntity = ServerConfigEntity(
            id = 1,
            port = config.port,
            isServerEnabled = config.isServerEnabled,
            customPluginUrlsJson = json.encodeToString(config.customPluginUrls),
            defaultPlaylistId = config.defaultPlaylistId,
            accessPin = config.accessPin
        )
    }
}
