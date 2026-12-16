package com.streamflow.iptv.domain.service

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-local signal used by background sync workers to defer heavy work while playback is
 * active. Player/session owners call [markPlaybackActive] / [markPlaybackInactive].
 */
object PlaybackActivitySignal {
    private val playbackActive = AtomicBoolean(false)

    fun markPlaybackActive() {
        playbackActive.set(true)
    }

    fun markPlaybackInactive() {
        playbackActive.set(false)
    }

    fun isPlaybackActive(): Boolean = playbackActive.get()
}
