package com.futboltv.espn.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ServerConfig(
    val port: Int = 8080,
    val isServerEnabled: Boolean = true,
    val customPluginUrls: List<String> = emptyList(),
    val defaultPlaylistId: String? = null,
    val accessPin: String? = null
)
