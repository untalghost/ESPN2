package com.futboltv.espn.ui.viewmodel

import android.app.Application
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.futboltv.espn.data.iptv.ChannelCategoryHelper
import com.futboltv.espn.data.model.Channel
import com.futboltv.espn.data.model.FootballMatch
import com.futboltv.espn.data.repository.IPTVRepository
import com.futboltv.espn.ui.player.AudioTrackOption
import com.futboltv.espn.ui.player.TVPlayerUiState
import com.futboltv.espn.ui.player.VideoQualityOption
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class TVPlayerViewModel(
    application: Application,
    private val repository: IPTVRepository
) : AndroidViewModel(application), Player.Listener {

    companion object {
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/119.0.0.0 Safari/537.36"
        private const val OSD_AUTO_HIDE_MS = 6000L
        private const val MAX_AUTO_RELOAD_ATTEMPTS = 8
        private const val BUFFERING_STALL_TIMEOUT_MS = 15_000L
        private const val HEALTHY_RESET_DELAY_MS = 5_000L
    }

    private val _uiState = MutableStateFlow(TVPlayerUiState())
    val uiState: StateFlow<TVPlayerUiState> = _uiState.asStateFlow()

    private var _player: ExoPlayer? = null
    val player: ExoPlayer? get() = _player

    private var httpDataSourceFactory: DefaultHttpDataSource.Factory? = null
    private var osdTimerJob: Job? = null
    private var failoverJob: Job? = null
    private var playlistJob: Job? = null
    private var reconnectJob: Job? = null
    private var bufferingTimeoutJob: Job? = null
    private var healthyPlaybackJob: Job? = null

    private var reconnectAttempts = 0
    private var userPaused = false

    private fun ensurePlayerInitialized(): ExoPlayer {
        _player?.let { return it }

        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(DEFAULT_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(15_000)
        httpDataSourceFactory = dataSourceFactory

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000,
                45_000,
                1_200,
                2_500
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val mediaSourceFactory = DefaultMediaSourceFactory(getApplication<Application>())
            .setDataSourceFactory(dataSourceFactory as DataSource.Factory)

        return ExoPlayer.Builder(getApplication())
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(this@TVPlayerViewModel)
                playWhenReady = true
                _player = this
            }
    }

    private fun applyChannelHeaders(channel: Channel?) {
        val factory = httpDataSourceFactory ?: return
        val ua = channel?.userAgent?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT
        factory.setUserAgent(ua)

        val headers = LinkedHashMap<String, String>()
        if (channel != null) {
            headers.putAll(channel.headers)
            if (!channel.referer.isNullOrBlank()) {
                headers["Referer"] = channel.referer
            }
        }
        factory.setDefaultRequestProperties(headers)
    }

    private fun loadZappingNeighbors(channel: Channel) {
        playlistJob?.cancel()
        playlistJob = viewModelScope.launch {
            try {
                val category = channel.category.ifBlank {
                    ChannelCategoryHelper.CATEGORY_ALL
                }
                val neighbors = repository.getChannelsForCategoryPaged(category, limit = 150, offset = 0)
                val finalList = if (neighbors.any { it.id == channel.id }) {
                    neighbors
                } else {
                    listOf(channel) + neighbors
                }
                val idx = finalList.indexOfFirst { it.id == channel.id }.coerceAtLeast(0)
                _uiState.update {
                    it.copy(
                        playlist = finalList,
                        currentIndex = idx
                    )
                }
            } catch (_: Exception) {
                // Keep at least current channel
            }
        }
    }

    fun playChannel(channel: Channel, keepOsdVisible: Boolean = false) {
        ensurePlayerInitialized()
        cancelReloadJobs()
        reconnectAttempts = 0
        userPaused = false

        val existingPlaylist = _uiState.value.playlist
        val foundIndex = existingPlaylist.indexOfFirst { c -> c.id == channel.id }
        val currentPlaylist = if (foundIndex >= 0) existingPlaylist else listOf(channel)
        val urls = (listOf(channel.streamUrl) + channel.backupUrls).filter { it.isNotBlank() }

        if (!keepOsdVisible) {
            osdTimerJob?.cancel()
        }

        _uiState.update {
            it.copy(
                playlist = currentPlaylist,
                currentChannel = channel,
                currentMatch = null,
                currentIndex = if (foundIndex >= 0) foundIndex else 0,
                activeUrlIndex = 0,
                totalUrlsCount = urls.size,
                isOsdVisible = keepOsdVisible,
                audioTracks = emptyList(),
                videoQualities = emptyList(),
                selectedAudioTrackIndex = null,
                selectedVideoQualityIndex = null,
                showAudioDialog = false,
                showQualityDialog = false,
                errorMessage = null,
                failoverNotice = null
            )
        }
        prepareMediaSource()
        if (keepOsdVisible) {
            resetOsdTimer()
        }
        if (foundIndex < 0) {
            loadZappingNeighbors(channel)
        }
    }

    fun playMatch(match: FootballMatch) {
        ensurePlayerInitialized()
        cancelReloadJobs()
        reconnectAttempts = 0
        userPaused = false

        val channel = match.channels.firstOrNull()
            ?: _uiState.value.playlist.find { it.name.contains(match.league, ignoreCase = true) }
        val streamUrls = if (match.streamUrls.isNotEmpty()) {
            match.streamUrls
        } else {
            channel?.let { (listOf(it.streamUrl) + it.backupUrls).filter { u -> u.isNotBlank() } } ?: emptyList()
        }

        osdTimerJob?.cancel()
        _uiState.update {
            it.copy(
                currentChannel = channel,
                currentMatch = match,
                activeUrlIndex = 0,
                totalUrlsCount = streamUrls.size,
                isOsdVisible = false,
                audioTracks = emptyList(),
                videoQualities = emptyList(),
                selectedAudioTrackIndex = null,
                selectedVideoQualityIndex = null,
                showAudioDialog = false,
                showQualityDialog = false,
                errorMessage = null,
                failoverNotice = null
            )
        }
        prepareMediaSource()
    }

    private fun getAvailableStreamUrls(state: TVPlayerUiState): List<String> {
        val match = state.currentMatch
        if (match != null) {
            if (match.streamUrls.isNotEmpty()) return match.streamUrls
            val ch = match.channels.firstOrNull() ?: state.currentChannel
            if (ch != null) return (listOf(ch.streamUrl) + ch.backupUrls).filter { it.isNotBlank() }
        }
        val channel = state.currentChannel
        if (channel != null) {
            return (listOf(channel.streamUrl) + channel.backupUrls).filter { it.isNotBlank() }
        }
        return emptyList()
    }

    private fun prepareMediaSource() {
        val state = _uiState.value
        val urls = getAvailableStreamUrls(state)

        if (urls.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "No hay URL de transmisión disponible", isBuffering = false) }
            return
        }

        val url = urls.getOrNull(state.activeUrlIndex) ?: return
        applyChannelHeaders(state.currentChannel)
        _uiState.update { it.copy(currentStreamUrl = url, isBuffering = true) }

        val mediaItemBuilder = MediaItem.Builder().setUri(url)

        val cleanUrl = url.lowercase()
        when {
            cleanUrl.contains(".m3u8") -> {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            cleanUrl.contains(".mpd") -> {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            }
            cleanUrl.endsWith(".ts") -> {
                mediaItemBuilder.setMimeType(MimeTypes.VIDEO_MP2T)
            }
        }

        val title = state.currentMatch?.let { "${it.homeTeam} vs ${it.awayTeam}" } ?: state.currentChannel?.name ?: "Canal"
        mediaItemBuilder.setMediaMetadata(
            MediaMetadata.Builder().setTitle(title).build()
        )

        _player?.apply {
            stop()
            setMediaItem(mediaItemBuilder.build())
            prepare()
            playWhenReady = true
            play()
        }
    }

    fun stopPlayback() {
        _player?.stop()
        _player?.clearMediaItems()
        osdTimerJob?.cancel()
        failoverJob?.cancel()
        playlistJob?.cancel()
        cancelReloadJobs()
        reconnectAttempts = 0
        userPaused = false
        _uiState.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                currentChannel = null,
                currentMatch = null,
                showAudioDialog = false,
                showQualityDialog = false,
                errorMessage = null,
                failoverNotice = null,
                isOsdVisible = false
            )
        }
    }

    fun retryCurrentStream() {
        reconnectAttempts = 0
        userPaused = false
        cancelReloadJobs()
        _uiState.update {
            it.copy(
                activeUrlIndex = 0,
                errorMessage = null,
                failoverNotice = "Reconectando señal...",
                isBuffering = true
            )
        }
        prepareMediaSource()
    }

    private fun cancelReloadJobs() {
        reconnectJob?.cancel()
        bufferingTimeoutJob?.cancel()
        healthyPlaybackJob?.cancel()
    }

    fun nextChannel(keepOsdVisible: Boolean = false) {
        val state = _uiState.value
        if (state.playlist.isEmpty()) return

        val nextIndex = (state.currentIndex + 1) % state.playlist.size
        playChannel(state.playlist[nextIndex], keepOsdVisible = keepOsdVisible)
    }

    fun previousChannel(keepOsdVisible: Boolean = false) {
        val state = _uiState.value
        if (state.playlist.isEmpty()) return

        val prevIndex = if (state.currentIndex <= 0) state.playlist.size - 1 else state.currentIndex - 1
        playChannel(state.playlist[prevIndex], keepOsdVisible = keepOsdVisible)
    }

    fun togglePlayPause() {
        _player?.let { p ->
            if (p.isPlaying || p.playWhenReady) {
                userPaused = true
                cancelReloadJobs()
                p.pause()
            } else {
                userPaused = false
                if (p.playbackState == Player.STATE_ENDED || p.playbackState == Player.STATE_IDLE) {
                    prepareMediaSource()
                } else {
                    p.play()
                }
            }
        }
        resetOsdTimer()
    }

    fun toggleAspectRatio() {
        _uiState.update { it.copy(aspectRatio = it.aspectRatio.next()) }
        resetOsdTimer()
    }

    fun showOsd() {
        _uiState.update { it.copy(isOsdVisible = true) }
        resetOsdTimer()
    }

    fun hideOsd() {
        _uiState.update { it.copy(isOsdVisible = false) }
        osdTimerJob?.cancel()
    }

    fun keepOsdAlive() {
        if (_uiState.value.isOsdVisible && !_uiState.value.showAudioDialog && !_uiState.value.showQualityDialog) {
            resetOsdTimer()
        }
    }

    private fun resetOsdTimer() {
        osdTimerJob?.cancel()
        osdTimerJob = viewModelScope.launch {
            _uiState.update { it.copy(isOsdVisible = true) }
            delay(OSD_AUTO_HIDE_MS)
            _uiState.update { it.copy(isOsdVisible = false) }
        }
    }

    // Player Listeners

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        _uiState.update { it.copy(isPlaying = isPlaying) }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        _uiState.update {
            it.copy(isBuffering = playbackState == Player.STATE_BUFFERING)
        }

        when (playbackState) {
            Player.STATE_READY -> {
                bufferingTimeoutJob?.cancel()
                _uiState.update { it.copy(errorMessage = null) }
                if (_player?.playWhenReady == true && !userPaused) {
                    healthyPlaybackJob?.cancel()
                    healthyPlaybackJob = viewModelScope.launch {
                        delay(HEALTHY_RESET_DELAY_MS)
                        reconnectAttempts = 0
                        _uiState.update { it.copy(failoverNotice = null) }
                    }
                }
            }
            Player.STATE_BUFFERING -> {
                healthyPlaybackJob?.cancel()
                if (_player?.playWhenReady == true && !userPaused && hasActiveMedia()) {
                    bufferingTimeoutJob?.cancel()
                    bufferingTimeoutJob = viewModelScope.launch {
                        delay(BUFFERING_STALL_TIMEOUT_MS)
                        handleSignalCut(reason = "Señal congelada o sin datos")
                    }
                }
            }
            Player.STATE_ENDED -> {
                healthyPlaybackJob?.cancel()
                bufferingTimeoutJob?.cancel()
                if (!userPaused && _player?.playWhenReady == true && hasActiveMedia()) {
                    handleSignalCut(reason = "Señal interrumpida")
                }
            }
            else -> Unit
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        handleSignalCut(reason = "Señal cortada")
    }

    private fun hasActiveMedia(): Boolean {
        val state = _uiState.value
        return state.currentChannel != null || state.currentMatch != null
    }

    private fun handleSignalCut(reason: String) {
        if (userPaused || !hasActiveMedia()) return
        cancelReloadJobs()

        val state = _uiState.value
        val urls = getAvailableStreamUrls(state)
        if (urls.isEmpty()) {
            _uiState.update {
                it.copy(
                    errorMessage = "No hay URL de transmisión disponible",
                    isBuffering = false,
                    failoverNotice = null
                )
            }
            return
        }

        if (state.activeUrlIndex < urls.size - 1) {
            val nextUrlIndex = state.activeUrlIndex + 1
            _uiState.update {
                it.copy(
                    activeUrlIndex = nextUrlIndex,
                    errorMessage = null,
                    isBuffering = true,
                    failoverNotice = "$reason. Probando enlace de respaldo (${nextUrlIndex + 1}/${urls.size})..."
                )
            }
            reconnectJob = viewModelScope.launch {
                delay(500L)
                if (!userPaused && hasActiveMedia()) {
                    prepareMediaSource()
                }
            }
            return
        }

        if (reconnectAttempts < MAX_AUTO_RELOAD_ATTEMPTS) {
            reconnectAttempts += 1
            val backoffMs = minOf(1500L + (reconnectAttempts - 1) * 1000L, 6000L)
            _uiState.update {
                it.copy(
                    activeUrlIndex = 0,
                    errorMessage = null,
                    isBuffering = true,
                    failoverNotice = "$reason. Recargando señal automáticamente ($reconnectAttempts/$MAX_AUTO_RELOAD_ATTEMPTS)..."
                )
            }
            reconnectJob = viewModelScope.launch {
                delay(backoffMs)
                if (!userPaused && hasActiveMedia()) {
                    prepareMediaSource()
                }
            }
        } else {
            failoverJob?.cancel()
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    failoverNotice = null,
                    errorMessage = "No se pudo recuperar la señal después de $MAX_AUTO_RELOAD_ATTEMPTS intentos automáticos."
                )
            }
        }
    }

    override fun onTracksChanged(tracks: Tracks) {
        updateTrackOptions(tracks)
    }

    private fun updateTrackOptions(tracks: Tracks) {
        val audioTracks = mutableListOf<AudioTrackOption>()
        val rawVideoQualities = mutableListOf<VideoQualityOption>()

        tracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type == C.TRACK_TYPE_AUDIO) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val lang = format.language?.takeIf { it != "und" }?.uppercase()
                    val baseLabel = format.label ?: "Audio ${audioTracks.size + 1}"
                    val displayLabel = if (lang != null && !baseLabel.contains(lang, ignoreCase = true)) {
                        "$baseLabel ($lang)"
                    } else {
                        baseLabel
                    }
                    audioTracks.add(
                        AudioTrackOption(
                            groupIndex = groupIndex,
                            trackIndex = i,
                            label = displayLabel,
                            language = format.language ?: "und",
                            isSelected = group.isTrackSelected(i)
                        )
                    )
                }
            } else if (group.type == C.TRACK_TYPE_VIDEO) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    if (format.height > 0) {
                        val fpsLabel = if (format.frameRate > 45f) " 60fps" else ""
                        rawVideoQualities.add(
                            VideoQualityOption(
                                groupIndex = groupIndex,
                                trackIndex = i,
                                label = "${format.height}p$fpsLabel",
                                width = format.width,
                                height = format.height,
                                bitrate = format.bitrate,
                                isAuto = false,
                                isSelected = group.isTrackSelected(i)
                            )
                        )
                    }
                }
            }
        }

        val videoQualities = rawVideoQualities
            .sortedWith(compareByDescending<VideoQualityOption> { it.height }.thenByDescending { it.bitrate })
            .distinctBy { it.label }

        val hasVideoOverride = _player?.trackSelectionParameters?.overrides?.any { (_, override) ->
            override.type == C.TRACK_TYPE_VIDEO
        } == true

        _uiState.update {
            it.copy(
                audioTracks = audioTracks,
                videoQualities = videoQualities,
                selectedAudioTrackIndex = audioTracks.indexOfFirst { t -> t.isSelected }.takeIf { idx -> idx != -1 },
                selectedVideoQualityIndex = if (hasVideoOverride) {
                    videoQualities.indexOfFirst { v -> v.isSelected }.takeIf { idx -> idx != -1 }
                } else {
                    null
                }
            )
        }
    }

    fun selectAudioTrack(index: Int) {
        val option = _uiState.value.audioTracks.getOrNull(index)
        val trackGroup = option?.let { _player?.currentTracks?.groups?.getOrNull(it.groupIndex) }
        if (option != null && trackGroup != null) {
            _player?.let { p ->
                p.trackSelectionParameters = p.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(TrackSelectionOverride(trackGroup.mediaTrackGroup, option.trackIndex))
                    .build()
            }
        }

        _uiState.update { it.copy(showAudioDialog = false) }
        resetOsdTimer()
    }

    fun selectVideoQuality(index: Int?) {
        _player?.let { p ->
            if (index == null) {
                p.trackSelectionParameters = p.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .build()
            } else {
                val option = _uiState.value.videoQualities.getOrNull(index)
                val trackGroup = option?.let { p.currentTracks.groups.getOrNull(it.groupIndex) }
                if (option != null && trackGroup != null) {
                    p.trackSelectionParameters = p.trackSelectionParameters
                        .buildUpon()
                        .setOverrideForType(TrackSelectionOverride(trackGroup.mediaTrackGroup, option.trackIndex))
                        .build()
                }
            }
        }
        _uiState.update {
            it.copy(
                showQualityDialog = false,
                selectedVideoQualityIndex = index
            )
        }
        resetOsdTimer()
    }

    fun toggleAudioDialog(show: Boolean) {
        _uiState.update { it.copy(showAudioDialog = show) }
        if (show) osdTimerJob?.cancel() else resetOsdTimer()
    }

    fun toggleQualityDialog(show: Boolean) {
        _uiState.update { it.copy(showQualityDialog = show) }
        if (show) osdTimerJob?.cancel() else resetOsdTimer()
    }

    override fun onCleared() {
        super.onCleared()
        _player?.release()
        _player = null
        osdTimerJob?.cancel()
        failoverJob?.cancel()
        playlistJob?.cancel()
        cancelReloadJobs()
    }

    class Factory(
        private val application: Application,
        private val repository: IPTVRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TVPlayerViewModel(application, repository) as T
        }
    }
}
