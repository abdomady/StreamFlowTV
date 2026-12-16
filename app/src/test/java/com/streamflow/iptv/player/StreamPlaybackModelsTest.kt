package com.streamflow.iptv.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamPlaybackModelsTest {

    @Test
    fun `buildLiveSource builds dynamic ts url with normalized host and trimmed creds`() {
        val source = StreamUrlBuilder.buildLiveSource(
            PlaybackRequest(
                host = "http://example.com:8080/",
                username = " user ",
                password = " pass ",
                streamId = 42,
                liveFormat = LiveStreamFormat.MPEG_TS,
                userAgent = "IPTVSmartersPro",
            ),
        )

        assertEquals("http://example.com:8080/live/user/pass/42.ts", source.uri)
        assertEquals("IPTVSmartersPro", source.userAgent)
        assertEquals(LiveStreamFormat.MPEG_TS, source.liveFormat)
    }

    @Test
    fun `buildLiveSource supports m3u8 failover format`() {
        val source = StreamUrlBuilder.buildLiveSource(
            PlaybackRequest(
                host = "https://portal.example",
                username = "u",
                password = "p",
                streamId = 7,
                liveFormat = LiveStreamFormat.HLS,
            ),
        )

        assertEquals("https://portal.example/live/u/p/7.m3u8", source.uri)
        assertEquals(LiveStreamFormat.HLS, source.liveFormat)
        assertEquals(PlaybackKind.LIVE, source.kind)
    }

    @Test
    fun `toggle switches between ts and m3u8`() {
        assertEquals(LiveStreamFormat.HLS, LiveStreamFormat.MPEG_TS.toggled())
        assertEquals(LiveStreamFormat.MPEG_TS, LiveStreamFormat.HLS.toggled())
    }

    @Test
    fun `buildSource builds VOD movie url and falls back to mp4`() {
        val source = StreamUrlBuilder.buildSource(
            PlaybackRequest(
                host = "http://panel.example.com:8080/",
                username = "u",
                password = "p",
                streamId = 99,
                kind = PlaybackKind.VOD,
                containerExtension = "mkv",
            ),
        )
        assertEquals("http://panel.example.com:8080/movie/u/p/99.mkv", source.uri)
        assertEquals(PlaybackKind.VOD, source.kind)
        assertEquals("mkv", source.containerExtension)

        val fallback = StreamUrlBuilder.buildSource(
            PlaybackRequest(host = "http://panel.example.com:8080", username = "u", password = "p", streamId = 5, kind = PlaybackKind.VOD),
        )
        assertEquals("http://panel.example.com:8080/movie/u/p/5.mp4", fallback.uri)
    }

    @Test
    fun `buildSource builds series episode url with container extension`() {
        val source = StreamUrlBuilder.buildSource(
            PlaybackRequest(
                host = "https://portal.example",
                username = "user",
                password = "pass",
                streamId = 1234,
                kind = PlaybackKind.SERIES_EPISODE,
                containerExtension = ".MP4",
            ),
        )
        assertEquals("https://portal.example/series/user/pass/1234.mp4", source.uri)
        assertEquals(PlaybackKind.SERIES_EPISODE, source.kind)
    }

    @Test
    fun `buildSource sanitizes and allowlists non-live container extensions`() {
        fun uriFor(extension: String?, kind: PlaybackKind = PlaybackKind.VOD): String =
            StreamUrlBuilder.buildSource(
                PlaybackRequest(
                    host = "http://panel.example.com:8080",
                    username = "u",
                    password = "p",
                    streamId = 12,
                    kind = kind,
                    containerExtension = extension,
                ),
            ).uri

        assertEquals("http://panel.example.com:8080/movie/u/p/12.mkv", uriFor("  .MKV  "))
        assertEquals("http://panel.example.com:8080/movie/u/p/12.ts", uriFor("ts"))
        assertEquals("http://panel.example.com:8080/series/u/p/12.m3u8", uriFor("m3u8", PlaybackKind.SERIES_EPISODE))

        // Path/query fragments, unknown containers, dots and blanks never reach the URL.
        listOf("mp4;rm -rf /", "../mp4", "mp4?token=x", "exe", "", ".", "  ", null).forEach { raw ->
            assertEquals("http://panel.example.com:8080/movie/u/p/12.mp4", uriFor(raw))
        }
    }

    @Test
    fun `buildSource escapes credentials and rejects invalid host`() {
        val source = StreamUrlBuilder.buildSource(
            PlaybackRequest(
                host = "https://portal.example",
                username = "user/name",
                password = "p?word#1",
                streamId = 12,
            ),
        )
        assertEquals("https://portal.example/live/user%2Fname/p%3Fword%231/12.ts", source.uri)
        assertThrows(IllegalArgumentException::class.java) {
            StreamUrlBuilder.buildSource(PlaybackRequest("not a host", "u", "p", 1))
        }
    }

    @Test
    fun `buildLiveSource rejects invalid request`() {
        assertThrows(IllegalArgumentException::class.java) {
            StreamUrlBuilder.buildLiveSource(
                PlaybackRequest(host = "http://x", username = "u", password = "p", streamId = 0),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            StreamUrlBuilder.buildLiveSource(
                PlaybackRequest(host = "http://x", username = " ", password = "p", streamId = 1),
            )
        }
    }
}

class PlayerAudioCodecPolicyTest {

    @Test
    fun `detects codecs that need ffmpeg fallback planning`() {
        assertTrue(PlayerAudioCodecPolicy.requiresFfmpegFallback("audio/ac3"))
        assertTrue(PlayerAudioCodecPolicy.requiresFfmpegFallback("audio/eac3"))
        assertTrue(PlayerAudioCodecPolicy.requiresFfmpegFallback("ec-3"))
        assertTrue(PlayerAudioCodecPolicy.requiresFfmpegFallback("dts"))
        assertEquals(false, PlayerAudioCodecPolicy.requiresFfmpegFallback("audio/mp4a-latm"))
    }
}
