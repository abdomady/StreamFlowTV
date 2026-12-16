package com.streamflow.iptv.ui.image

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowRadius

/** Shared sizing for artwork thumbnails. All values are at or below the 100x100 project limit. */
object ArtworkSizes {
    const val MaxRequestPx = 100
    val Compact: Dp = 40.dp
    val Row: Dp = 48.dp
    val Detail: Dp = 56.dp
}

/**
 * App-wide [ImageLoader] for catalog and library artwork. One instance is reused so its explicit
 * memory and disk caches are shared by every [StreamFlowArtwork] instead of being recreated.
 */
object StreamFlowImageLoaderProvider {
    private const val MEMORY_CACHE_RATIO = 0.15
    private const val DISK_CACHE_BYTES = 24L * 1024L * 1024L
    private const val CROSSFADE_MS = 150

    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }
    }

    private fun create(context: Context): ImageLoader = ImageLoader.Builder(context)
        .memoryCache {
            MemoryCache.Builder(context)
                .maxSizePercent(MEMORY_CACHE_RATIO)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("streamflow_artwork_cache"))
                .maxSizeBytes(DISK_CACHE_BYTES)
                .build()
        }
        .crossfade(CROSSFADE_MS)
        .build()
}

/**
 * Artwork thumbnail with a dark-cinema monogram visible while loading, when the URL is missing,
 * and when the request fails. Successful images cover the monogram.
 */
@Composable
fun StreamFlowArtwork(
    imageUrl: String?,
    title: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val imageLoader = remember(context) { StreamFlowImageLoaderProvider.get(context) }
    val url = imageUrl?.trim().takeUnless { it.isNullOrEmpty() }
    val shape = RoundedCornerShape(StreamFlowRadius.xs)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(StreamFlowColors.SurfaceElevated)
            .semantics { contentDescription = "$title artwork" },
        contentAlignment = Alignment.Center,
    ) {
        ArtworkMonogram(title)
        if (url != null) {
            val request = remember(context, url) {
                ImageRequest.Builder(context)
                    .data(url)
                    .size(ArtworkSizes.MaxRequestPx, ArtworkSizes.MaxRequestPx)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                imageLoader = imageLoader,
            )
        }
    }
}

@Composable
private fun ArtworkMonogram(title: String) {
    val initial = title.trim().take(1).uppercase().ifEmpty { "–" }
    Text(
        text = initial,
        color = StreamFlowColors.TextSecondary,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
