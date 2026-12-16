package com.streamflow.iptv.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.streamflow.iptv.domain.service.PlaybackActivitySignal
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.domain.model.ContentType
import com.streamflow.iptv.domain.model.LibraryItem
import com.streamflow.iptv.domain.model.LibraryItemKind
import com.streamflow.iptv.domain.model.LibraryKey
import com.streamflow.iptv.domain.repository.UserLibraryRepository
import com.streamflow.iptv.player.PlaybackRequest
import com.streamflow.iptv.player.PlaybackKind
import com.streamflow.iptv.player.StreamFlowPlayerSession
import com.streamflow.iptv.ui.session.AccountSession
import com.streamflow.iptv.ui.session.SessionStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlayerViewModel(
    private val libraryRepository: UserLibraryRepository,
    private val sessionFactory: () -> StreamFlowPlayerSession,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {
    private val mutableSession = MutableStateFlow(sessionFactory())
    val session: StreamFlowPlayerSession get() = mutableSession.value
    val sessionFlow: StateFlow<StreamFlowPlayerSession> = mutableSession.asStateFlow()
    private val mutable = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = mutable.asStateFlow()
    private var tickerJob: Job? = null
    private var lastRequest: PlaybackRequest? = null
    private var lastChannel: LiveChannel? = null
    private var lastTitle: String? = null
    private var lastContentType: ContentType = ContentType.LIVE
    private var lastLibraryItem: LibraryItem? = null
    private var resumeOnForeground = false
    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) { syncPlayerState() }
        override fun onIsPlayingChanged(isPlaying: Boolean) { syncPlayerState() }
        override fun onPlayerError(error: PlaybackException) {
            if (session.isRecoveryInProgress) return
            mutable.update {
                it.copy(isBuffering = false, isPlaying = false, errorMessage = error.message ?: "Playback error.")
            }
            PlaybackActivitySignal.markPlaybackInactive()
        }
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) { syncPlayerState() }
    }
    init {
        session.player.addListener(playerListener)
        startTicker()
    }
    fun play(channel: LiveChannel, account: AccountSession) {
        val host = account.host.trim()
        val username = account.username.trim()
        val password = account.password
        if (!account.isAuthenticated || host.isBlank() || username.isBlank() || password.isBlank()) {
            mutable.update { it.copy(selectedChannel = channel, errorMessage = "Sign in and sync before playback.") }
            return
        }
        startPlayback(
            request = PlaybackRequest(
                host = host,
                username = username,
                password = password,
                streamId = channel.streamId,
                liveFormat = mutable.value.liveFormat,
            ),
            channel = channel,
            recordHistory = true,
            title = channel.name,
            contentType = ContentType.LIVE,
            libraryItem = LibraryItem(
                key = LibraryKey(ContentType.LIVE, LibraryItemKind.LIVE, channel.streamId),
                title = channel.name,
                imageUrl = channel.streamIcon,
                categoryId = channel.categoryId,
                containerExtension = channel.containerExtension,
            ),
        )
    }
    fun playVod(
        streamId: Int,
        title: String,
        extension: String?,
        account: AccountSession,
        imageUrl: String? = null,
        categoryId: String? = null,
    ) {
        playNonLive(streamId, title, extension, PlaybackKind.VOD, ContentType.VOD, account, imageUrl = imageUrl, categoryId = categoryId)
    }
    fun playSeriesEpisode(
        episode: SeriesEpisode,
        account: AccountSession,
        imageUrl: String? = null,
        categoryId: String? = null,
    ) {
        playNonLive(
            episode.episodeId,
            episode.title,
            episode.containerExtension,
            PlaybackKind.SERIES_EPISODE,
            ContentType.SERIES,
            account,
            seriesId = episode.seriesId,
            season = episode.season,
            episodeNum = episode.episodeNum,
            imageUrl = imageUrl,
            categoryId = categoryId,
        )
    }
    private fun playNonLive(
        streamId: Int,
        title: String,
        extension: String?,
        kind: PlaybackKind,
        contentType: ContentType,
        account: AccountSession,
        seriesId: Int? = null,
        season: Int? = null,
        episodeNum: Int? = null,
        imageUrl: String? = null,
        categoryId: String? = null,
    ) {
        if (!account.isAuthenticated || account.host.isBlank() || account.username.isBlank() || account.password.isBlank()) {
            mutable.update { it.copy(selectedTitle = title, errorMessage = "Sign in and sync before playback.") }
            return
        }
        startPlayback(
            request = PlaybackRequest(account.host, account.username, account.password, streamId, kind = kind, containerExtension = extension),
            channel = null,
            recordHistory = true,
            title = title,
            contentType = contentType,
            libraryItem = LibraryItem(
                key = LibraryKey(
                    contentType,
                    if (kind == PlaybackKind.VOD) LibraryItemKind.VOD else LibraryItemKind.SERIES_EPISODE,
                    streamId,
                ),
                title = title,
                imageUrl = imageUrl,
                categoryId = categoryId,
                containerExtension = extension,
                seriesId = seriesId,
                season = season,
                episodeNum = episodeNum,
            ),
        )
    }
    fun togglePlayPause() {
        val active = session
        if (active.isReleased) {
            mutable.update { it.copy(errorMessage = "Playback was stopped. Returning to the app restores it.") }
            return
        }
        val player = active.player
        if (player.isPlaying) {
            player.pause()
            mutable.update { it.copy(isPlaying = false, userMessage = "Paused") }
            PlaybackActivitySignal.markPlaybackInactive()
        } else {
            player.play()
            mutable.update { it.copy(isPlaying = true, userMessage = "Playing") }
            PlaybackActivitySignal.markPlaybackActive()
            startTicker()
        }
    }
    fun seekBy(deltaMs: Long) {
        val active = session
        if (active.isReleased) return
        val player = active.player
        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
        val maxPosition = when {
            duration != null -> duration
            player.isCurrentMediaItemLive -> {
                val liveEnd = player.currentLiveOffset.takeIf { it != C.TIME_UNSET && it >= 0L }
                    ?.let { player.currentPosition + it }
                liveEnd ?: player.currentPosition
            }
            else -> Long.MAX_VALUE
        }
        val target = (player.currentPosition + deltaMs).coerceIn(0L, maxPosition)
        player.seekTo(target)
        syncPlayerState()
    }
    fun retry() {
        val channel = lastChannel ?: mutable.value.selectedChannel
        if (channel == null && lastRequest == null) return
        val account = SessionStore.session.value.takeIf { it.isAuthenticated } ?: run {
            mutable.update { it.copy(errorMessage = "Sign in and sync before playback.") }
            return
        }
        mutable.update { it.copy(errorMessage = null, userMessage = "Retrying stream...") }
        if (channel != null) play(channel, account)
        else lastRequest?.let { request ->
            lastLibraryItem?.let { item ->
                startPlayback(request.copy(forceReconnectNonce = request.forceReconnectNonce + 1), null, true, lastTitle ?: "Player", lastContentType, item)
            }
        }
    }
    fun toggleFormat() {
        val next = mutable.value.liveFormat.toggled()
        mutable.update { it.copy(liveFormat = next, userMessage = "Format: ${next.extension.uppercase()}") }
        val channel = mutable.value.selectedChannel ?: return
        val account = SessionStore.session.value.takeIf { it.isAuthenticated } ?: return
        play(channel, account)
    }

    fun setFullscreen(value: Boolean) { mutable.update { it.copy(isFullscreen = value) } }

    fun onPictureInPictureModeChanged(active: Boolean) {
        ensureActiveSession()
        session.setPictureInPictureMode(active)
        mutable.update { it.copy(isInPictureInPicture = active) }
    }

    fun onAppForeground() {
        val shouldResume = resumeOnForeground
        resumeOnForeground = false
        ensureActiveSession()
        val request = lastRequest
        val channel = lastChannel
        if (shouldResume && request != null) {
            lastLibraryItem?.let { item ->
                startPlayback(request, channel, recordHistory = false, title = lastTitle ?: channel?.name ?: "Player", contentType = lastContentType, libraryItem = item)
            }
        } else {
            syncPlayerState()
        }
    }

    fun onAppBackground() {
        val active = session
        resumeOnForeground = !active.isReleased &&
            (active.player.isPlaying || active.player.playWhenReady)
    }

    fun ensureActiveSession() {
        if (!session.isReleased) return
        val replacement = sessionFactory()
        mutableSession.value = replacement
        replacement.player.addListener(playerListener)
        mutable.update {
            it.copy(isPlaying = false, isBuffering = false, positionMs = 0L, durationMs = 0L)
        }
    }

    fun syncPlayerState() {
        val active = session
        if (active.isReleased) {
            mutable.update { it.copy(isPlaying = false, isBuffering = false) }
            PlaybackActivitySignal.markPlaybackInactive()
            return
        }
        val player = active.player
        val playbackState = player.playbackState
        val buffering = playbackState == Player.STATE_BUFFERING
        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        val error = player.playerError?.message
        mutable.update { current ->
            current.copy(
                isPlaying = player.isPlaying,
                isBuffering = buffering,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                errorMessage = error ?: current.errorMessage?.takeIf { msg -> msg == "Retrying stream..." && buffering },
            )
        }
        if (player.isPlaying) PlaybackActivitySignal.markPlaybackActive() else PlaybackActivitySignal.markPlaybackInactive()
    }

    fun clearMessage() { mutable.update { it.copy(userMessage = null) } }
    fun clearError() { mutable.update { it.copy(errorMessage = null) } }

    private fun startPlayback(
        request: PlaybackRequest,
        channel: LiveChannel?,
        recordHistory: Boolean,
        title: String,
        contentType: ContentType,
        libraryItem: LibraryItem,
    ) {
        ensureActiveSession()
        lastRequest = request
        lastChannel = channel
        lastTitle = title
        lastContentType = contentType
        lastLibraryItem = libraryItem
        runCatching { session.play(request) }
            .onSuccess {
                mutable.update {
                    it.copy(
                        selectedChannel = channel,
                        selectedTitle = title,
                        playbackKind = request.kind,
                        isPlaying = true,
                        isBuffering = session.player.playbackState == Player.STATE_BUFFERING,
                        errorMessage = null,
                         userMessage = "Playing $title",
                    )
                }
                PlaybackActivitySignal.markPlaybackActive()
                if (recordHistory) persistHistory(libraryItem)
                startTicker()
            }
            .onFailure { error ->
                mutable.update {
                    it.copy(selectedChannel = channel, errorMessage = error.message ?: "Unable to start playback.")
                }
            }
    }
    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            while (isActive) {
                syncPlayerState()
                delay(1000)
            }
        }
    }
    private fun persistHistory(item: LibraryItem) {
        viewModelScope.launch {
            libraryRepository.recordPlayback(item, nowMs())
        }
    }
    override fun onCleared() {
        tickerJob?.cancel()
        runCatching { session.player.removeListener(playerListener) }
        session.release()
        super.onCleared()
    }
}
