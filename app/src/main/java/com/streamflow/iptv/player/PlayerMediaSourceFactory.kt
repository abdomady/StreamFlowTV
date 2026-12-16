package com.streamflow.iptv.player

import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import com.streamflow.iptv.data.remote.NetworkClientProvider
import okhttp3.OkHttpClient

class PlayerMediaSourceFactory(
    private val okHttpClient: OkHttpClient = NetworkClientProvider.provideOkHttpClient(),
) {
    fun create(source: PlaybackSource): MediaSource {
        // OkHttp client already follows HTTP/HTTPS redirects; UA is applied per source.
        val upstream = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(source.userAgent)
        val dataSourceFactory = DefaultDataSource.Factory(
            /* context = */ appContextUnsafe(),
            /* baseDataSourceFactory = */ upstream,
        )

        val isLive = source.kind == PlaybackKind.LIVE
        val mimeType = when {
            isLive && source.liveFormat == LiveStreamFormat.HLS -> MimeTypes.APPLICATION_M3U8
            isLive -> MimeTypes.VIDEO_MP2T
            source.containerExtension == "m3u8" -> MimeTypes.APPLICATION_M3U8
            source.containerExtension == "ts" -> MimeTypes.VIDEO_MP2T
            else -> null
        }
        val mediaItemBuilder = MediaItem.Builder().setUri(source.uri)
        if (mimeType != null) mediaItemBuilder.setMimeType(mimeType)
        if (isLive) {
            mediaItemBuilder.setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setTargetOffsetMs(PlayerFactory.targetLiveOffsetMs())
                    .setMinOffsetMs(LIVE_MIN_OFFSET_MS)
                    .setMaxOffsetMs(LIVE_MAX_OFFSET_MS)
                    .setMaxPlaybackSpeed(1.02f)
                    .build(),
            )
        }
        val mediaItem = mediaItemBuilder.build()

        val isHls = mimeType == MimeTypes.APPLICATION_M3U8
        return if (isHls) {
            HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItem)
        } else {
            val extractorsFactory = DefaultExtractorsFactory()
                .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES)
                .setTsExtractorTimestampSearchBytes(TS_TIMESTAMP_SEARCH_BYTES)
            ProgressiveMediaSource.Factory(dataSourceFactory, extractorsFactory)
                .createMediaSource(mediaItem)
        }
    }

    /**
     * DefaultDataSource.Factory needs a Context; we resolve lazily via the app context holder.
     * The holder is initialized by [PlayerContextProvider] from the application process.
     */
    private fun appContextUnsafe() = PlayerContextProvider.require()

    companion object {
        private const val TS_TIMESTAMP_SEARCH_BYTES: Int = 1500 * TsExtractor.TS_PACKET_SIZE
        private const val LIVE_MIN_OFFSET_MS: Long = 500L
        private const val LIVE_MAX_OFFSET_MS: Long = 5_000L
    }
}
