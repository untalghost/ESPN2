package com.futboltv.espn.ui.player

import androidx.media3.ui.AspectRatioFrameLayout
import com.futboltv.espn.data.model.Channel
import com.futboltv.espn.data.model.FootballMatch

enum class AspectRatioMode(val label: String, val resizeMode: Int) {
    FIT("FIT", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    FILL("FILL", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    ZOOM("ZOOM", AspectRatioFrameLayout.RESIZE_MODE_ZOOM);

    fun next(): AspectRatioMode = when (this) {
        FIT -> FILL
        FILL -> ZOOM
        ZOOM -> FIT
    }
}

data class AudioTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val isSelected: Boolean
)

data class VideoQualityOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val width: Int,
    val height: Int,
    val bitrate: Int,
    val isAuto: Boolean,
    val isSelected: Boolean
)

data class TVPlayerUiState(
    val currentChannel: Channel? = null,
    val currentMatch: FootballMatch? = null,
    val playlist: List<Channel> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val errorMessage: String? = null,
    val failoverNotice: String? = null,
    val currentStreamUrl: String = "",
    val activeUrlIndex: Int = 0,
    val totalUrlsCount: Int = 1,
    val aspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val isOsdVisible: Boolean = false,
    val audioTracks: List<AudioTrackOption> = emptyList(),
    val selectedAudioTrackIndex: Int? = null,
    val videoQualities: List<VideoQualityOption> = emptyList(),
    val selectedVideoQualityIndex: Int? = null, // null means Auto
    val showAudioDialog: Boolean = false,
    val showQualityDialog: Boolean = false,
    val showChannelsDrawer: Boolean = false
)
