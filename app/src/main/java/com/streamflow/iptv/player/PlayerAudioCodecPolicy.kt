package com.streamflow.iptv.player

/**
 * AC3/EAC3/DTS policy for Milestone 2.
 *
 * - Media3's DefaultRenderersFactory is configured with EXTENSION_RENDERER_MODE_PREFER and
 *   decoder fallback enabled, so platform/installed decoders are used when available.
 * - Android devices (especially AOSP/Chinese TV boxes) often lack DTS/AC3 platform decoders.
 * - Software FFmpeg decoding requires building Media3's decoder-ffmpeg extension from the
 *   matching Media3 source tag and bundling the produced .aar + JNI libs for target ABIs.
 *   No prebuilt FFmpeg binary is invented/bundled by this repo step.
 *
 * Until the FFmpeg extension artifact is built and added, this app:
 * 1) prefers extension renderers when present,
 * 2) falls back to other supported tracks/codecs when ExoPlayer can,
 * 3) surfaces playback errors when only unsupported AC3/EAC3/DTS audio is available.
 */
object PlayerAudioCodecPolicy {
    val passthroughRiskCodecs: Set<String> = setOf("ac3", "eac3", "ec-3", "dts")

    fun requiresFfmpegFallback(codecOrMimeHint: String?): Boolean {
        val value = codecOrMimeHint?.trim()?.lowercase().orEmpty()
        if (value.isBlank()) return false
        return passthroughRiskCodecs.any { value.contains(it) }
    }
}
