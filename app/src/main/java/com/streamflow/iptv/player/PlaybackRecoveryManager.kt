package com.streamflow.iptv.player

import android.os.SystemClock
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer

class PlaybackRecoveryManager(
    private val maxRetries: Int = MAX_RETRIES,
    private val windowMs: Long = RETRY_WINDOW_MS,
) {
    private var retryCount: Int = 0
    private var windowStartElapsedMs: Long = 0L

    fun onPlaybackStarted() {
        retryCount = 0
        windowStartElapsedMs = 0L
    }

    fun recover(
        player: ExoPlayer,
        error: PlaybackException,
        mediaSourceFactory: PlayerMediaSourceFactory,
        source: PlaybackSource,
        onFormatFallback: ((PlaybackSource) -> Unit)? = null,
    ): RecoveryDecision {
        val now = SystemClock.elapsedRealtime()
        if (windowStartElapsedMs == 0L || now - windowStartElapsedMs > windowMs) {
            windowStartElapsedMs = now
            retryCount = 0
        }
        if (retryCount >= maxRetries) {
            return RecoveryDecision.GaveUp(retryCount, error)
        }

        val isLive = source.kind == PlaybackKind.LIVE
        val resumePositionMs = if (isLive) 0L else player.currentPosition.coerceAtLeast(0L)
        val isBehindLiveWindow = isLive && isBehindLiveWindow(error)
        val fallbackSource = when {
            !isLive -> null
            isBehindLiveWindow -> null
            source.liveFormat == LiveStreamFormat.MPEG_TS ->
                source.copy(
                    uri = source.uri.removeSuffix(".ts") + ".m3u8",
                    liveFormat = LiveStreamFormat.HLS,
                    containerExtension = "m3u8",
                )
            source.liveFormat == LiveStreamFormat.HLS ->
                source.copy(
                    uri = source.uri.removeSuffix(".m3u8") + ".ts",
                    liveFormat = LiveStreamFormat.MPEG_TS,
                    containerExtension = "ts",
                )
            else -> null
        }
        val chosenSource = fallbackSource ?: source

        return runCatching {
            player.stop()
            player.clearMediaItems()
            player.setMediaSource(mediaSourceFactory.create(chosenSource))
            player.prepare()
            if (isBehindLiveWindow) {
                player.seekToDefaultPosition()
            } else if (!isLive && resumePositionMs > 0L) {
                player.seekTo(resumePositionMs)
            }
            player.playWhenReady = true
            retryCount++
            if (fallbackSource != null) {
                onFormatFallback?.invoke(fallbackSource)
            }
            RecoveryDecision.Retrying(
                attempt = retryCount,
                behindLiveWindow = isBehindLiveWindow,
                source = chosenSource,
            )
        }.getOrElse {
            RecoveryDecision.GaveUp(retryCount, error)
        }
    }

    private fun isBehindLiveWindow(error: PlaybackException): Boolean {
        var current: Throwable? = error
        while (current != null) {
            if (current is androidx.media3.exoplayer.source.BehindLiveWindowException) return true
            val name = current.javaClass.simpleName
            if (name.contains("BehindLiveWindowException")) return true
            current = current.cause
        }
        return false
    }

    sealed class RecoveryDecision {
        data class Retrying(
            val attempt: Int,
            val behindLiveWindow: Boolean,
            val source: PlaybackSource,
        ) : RecoveryDecision()

        data class GaveUp(val attempts: Int, val error: PlaybackException) : RecoveryDecision()
    }

    companion object {
        const val MAX_RETRIES: Int = 3
        private const val RETRY_WINDOW_MS: Long = 90_000L
    }
}
