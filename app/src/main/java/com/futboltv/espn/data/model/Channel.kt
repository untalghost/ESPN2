package com.futboltv.espn.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Channel(
    val id: String,
    val playlistId: String,
    val name: String,
    val logoUrl: String? = null,
    val groupTitle: String? = "General",
    val tvgId: String? = null,
    val tvgName: String? = null,
    val streamUrl: String,
    val backupUrls: List<String> = emptyList(),
    val headers: Map<String, String> = emptyMap(),
    val userAgent: String? = null,
    val referer: String? = null,
    val isFavorite: Boolean = false,
    val orderIndex: Int = 0,
    val isFootballChannel: Boolean = false,
    val category: String = ""
)
