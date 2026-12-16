package com.streamflow.iptv.player

import com.streamflow.iptv.domain.model.RemoteConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

enum class LiveStreamFormat(val extension: String) {
    MPEG_TS("ts"),
    HLS("m3u8");

    fun toggled(): LiveStreamFormat = when (this) {
        MPEG_TS -> HLS
        HLS -> MPEG_TS
    }
}

enum class PlaybackKind { LIVE, VOD, SERIES_EPISODE }

data class PlaybackRequest(
    val host: String,
    val username: String,
    val password: String,
    val streamId: Int,
    val liveFormat: LiveStreamFormat = LiveStreamFormat.MPEG_TS,
    val kind: PlaybackKind = PlaybackKind.LIVE,
    val containerExtension: String? = null,
    val userAgent: String = RemoteConfig.DEFAULT_USER_AGENT,
    val forceReconnectNonce: Long = 0L,
)

data class PlaybackSource(
    val uri: String,
    val userAgent: String,
    val liveFormat: LiveStreamFormat,
    val kind: PlaybackKind = PlaybackKind.LIVE,
    val containerExtension: String? = null,
)

object StreamUrlBuilder {
    private const val DEFAULT_NON_LIVE_EXTENSION = "mp4"

    /** Only these server-reported container extensions may become a URL path segment. */
    private val ALLOWED_NON_LIVE_EXTENSIONS = setOf(
        "mp4", "m4v", "mkv", "avi", "mov", "webm", "flv", "wmv", "mpg", "mpeg", "ogv", "3gp", "ts", "m3u8",
    )

    fun buildLiveSource(request: PlaybackRequest): PlaybackSource = buildSource(request.copy(kind = PlaybackKind.LIVE))

    fun buildSource(request: PlaybackRequest): PlaybackSource {
        val normalizedHost = RemoteConfig.normalizeHostUrl(request.host)
            ?: throw IllegalArgumentException("Invalid playback host")
        val baseUrl = normalizedHost.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid playback host")
        val username = request.username.trim()
        val password = request.password.trim()
        require(request.streamId > 0) { "streamId must be > 0" }
        require(username.isNotBlank()) { "username is required" }
        require(password.isNotBlank()) { "password is required" }
        val ext = resolveExtension(request)
        val path = when (request.kind) {
            PlaybackKind.LIVE -> "live"
            PlaybackKind.VOD -> "movie"
            PlaybackKind.SERIES_EPISODE -> "series"
        }
        val uri = baseUrl.newBuilder()
            .addPathSegment(path)
            .addPathSegment(username)
            .addPathSegment(password)
            .addPathSegment("${request.streamId}.$ext")
            .build()
            .toString()
        return PlaybackSource(
            uri = uri,
            userAgent = request.userAgent.ifBlank { RemoteConfig.DEFAULT_USER_AGENT },
            liveFormat = if (request.kind == PlaybackKind.LIVE) request.liveFormat else LiveStreamFormat.MPEG_TS,
            kind = request.kind,
            containerExtension = ext,
        )
    }

    private fun resolveExtension(request: PlaybackRequest): String {
        if (request.kind == PlaybackKind.LIVE) return request.liveFormat.extension
        val normalized = request.containerExtension
            ?.trim()
            ?.trimStart('.')
            ?.lowercase()
        return normalized?.takeIf { it in ALLOWED_NON_LIVE_EXTENSIONS } ?: DEFAULT_NON_LIVE_EXTENSION
    }
}
