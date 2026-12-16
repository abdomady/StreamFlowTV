package com.streamflow.iptv.player

import android.content.Context
import android.view.Window
import android.view.WindowManager
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import com.streamflow.iptv.domain.service.PlaybackActivitySignal
import com.streamflow.iptv.data.remote.NetworkClientProvider

/**
 * Owns a Media3 ExoPlayer instance and enforces lifecycle/wake/reconnect rules.
 * UI screens (Milestone 3) will bind to this session; no UI is created here.
 */
class StreamFlowPlayerSession(
    context: Context,
    private val okHttpClient: okhttp3.OkHttpClient = NetworkClientProvider.provideOkHttpClient(),
) {
    private val appContext = context.applicationContext
    private val mediaSourceFactory = PlayerMediaSourceFactory(okHttpClient)
    private val recoveryManager = PlaybackRecoveryManager()
    val player: ExoPlayer = PlayerFactory.create { appContext }

    @Volatile
    private var currentRequest: PlaybackRequest? = null
    @Volatile
    private var currentSource: PlaybackSource? = null
    private var boundWindow: Window? = null
    private var isInPictureInPictureMode: Boolean = false
    private var released: Boolean = false
    @Volatile
    private var recoveryInProgress: Boolean = false

    val isReleased: Boolean get() = released
    val isRecoveryInProgress: Boolean get() = recoveryInProgress

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                recoveryInProgress = false
                recoveryManager.onPlaybackStarted()
            }
            if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                PlaybackActivitySignal.markPlaybackInactive()
            }
            syncWakeLock(player.isPlaying || player.playWhenReady)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            PlaybackActivitySignal.apply {
                if (isPlaying) markPlaybackActive() else markPlaybackInactive()
            }
            syncWakeLock(isPlaying || player.playWhenReady)
        }

        override fun onPlayerError(error: PlaybackException) {
            val source = currentSource ?: return
            recoveryInProgress = true
            when (val decision = recoveryManager.recover(player, error, mediaSourceFactory, source) { fallback ->
                currentSource = fallback
                currentRequest = currentRequest?.copy(liveFormat = fallback.liveFormat)
            }) {
                is PlaybackRecoveryManager.RecoveryDecision.Retrying -> {
                    currentSource = decision.source
                    syncWakeLock(true)
                }
                is PlaybackRecoveryManager.RecoveryDecision.GaveUp -> {
                    recoveryInProgress = false
                    PlaybackActivitySignal.markPlaybackInactive()
                    syncWakeLock(false)
                }
            }
        }
    }

    init {
        PlayerContextProvider.init(appContext)
        player.addListener(listener)
    }

    fun bindWindow(window: Window?) {
        val old = boundWindow
        if (old != null && old !== window) {
            old.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        boundWindow = window
        syncWakeLock(player.isPlaying || player.playWhenReady)
    }

    fun setPictureInPictureMode(active: Boolean) {
        isInPictureInPictureMode = active
        syncWakeLock(player.isPlaying || player.playWhenReady)
    }

    fun play(request: PlaybackRequest) {
        val source = StreamUrlBuilder.buildSource(request)
        recoveryInProgress = false
        currentRequest = request
        currentSource = source
        recoveryManager.onPlaybackStarted()
        player.stop()
        player.clearMediaItems()
        player.setMediaSource(mediaSourceFactory.create(source))
        player.prepare()
        player.playWhenReady = true
        syncWakeLock(true)
    }

    fun toggleLiveFormat() {
        val request = currentRequest ?: return
        if (request.kind != PlaybackKind.LIVE) return
        play(request.copy(liveFormat = request.liveFormat.toggled()))
    }

    fun onStop() {
        if (isInPictureInPictureMode) return
        release()
    }

    fun release() {
        if (released) return
        released = true
        PlaybackActivitySignal.markPlaybackInactive()
        syncWakeLock(false)
        player.removeListener(listener)
        player.stop()
        player.clearMediaItems()
        player.release()
        boundWindow = null
    }

    private fun syncWakeLock(playing: Boolean) {
        val window = boundWindow ?: return
        runCatching {
            if (playing) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
}
