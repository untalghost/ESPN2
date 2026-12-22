package com.futboltv.espn.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class PlaylistType {
    M3U,
    XTREAM,
    CUSTOM_SERVER
}
