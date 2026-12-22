package com.futboltv.espn.data.model

import kotlinx.serialization.Serializable

@Serializable
data class StreamItem(
    val id: String,
    val title: String,
    val url: String,
    val logoUrl: String? = null,
    val category: String? = null,
    val groupTitle: String? = null,
    val tvgId: String? = null,
    val tvgName: String? = null,
    val drmType: String? = null,
    val licenseUrl: String? = null,
    val userAgent: String? = null,
    val referer: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val matchId: String? = null,
    val isLive: Boolean = true,
    val resolution: String? = null,
    val bitrate: Int? = null
)
