package com.streamflow.iptv.ui.player

import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.player.LiveStreamFormat

data class PlayerUiState(
    val selectedChannel: LiveChannel? = null,
    val selectedTitle: String? = null,
    val playbackKind: com.streamflow.iptv.player.PlaybackKind = com.streamflow.iptv.player.PlaybackKind.LIVE,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isFullscreen: Boolean = false,
    val isInPictureInPicture: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val liveFormat: LiveStreamFormat = LiveStreamFormat.MPEG_TS,
    val userMessage: String? = null,
    val errorMessage: String? = null,
)
