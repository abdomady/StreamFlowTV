package com.streamflow.iptv.data.remote

import android.util.JsonReader
import android.util.JsonToken
import com.streamflow.iptv.domain.model.LiveCategory
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.domain.model.RemoteConfig
import com.streamflow.iptv.domain.model.SeriesCategory
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.domain.model.SeriesInfo
import com.streamflow.iptv.domain.model.SeriesItem
import com.streamflow.iptv.domain.model.VodCategory
import com.streamflow.iptv.domain.model.VodDetails
import com.streamflow.iptv.domain.model.VodItem
import java.io.IOException
import java.io.InputStreamReader
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

class XtreamCatalogService(
    private val okHttpClient: OkHttpClient = NetworkClientProvider.provideOkHttpClient(),
    private val json: Json = NetworkClientProvider.provideLenientJson(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun streamLiveCategories(host: String, username: String, password: String, onCategory: suspend (LiveCategory) -> Unit): Int =
        withContext(ioDispatcher) { streamArray(buildActionUrl(host, username, password, ACTION_GET_LIVE_CATEGORIES), "live categories") { parseLiveCategory(it)?.let { c -> onCategory(c) } } }

    suspend fun streamLiveStreams(
        host: String,
        username: String,
        password: String,
        categoryId: String? = null,
        onChannel: suspend (LiveChannel?) -> Unit,
    ): LiveStreamScanStats = withContext(ioDispatcher) {
        scanArray(
            buildActionUrl(host, username, password, ACTION_GET_LIVE_STREAMS, categoryId = categoryId),
            "live streams",
            ::parseLiveChannel,
            onChannel,
        ).let { LiveStreamScanStats(it.first, it.second) }
    }

    suspend fun streamVodCategories(host: String, username: String, password: String, onCategory: suspend (VodCategory) -> Unit): Int =
        withContext(ioDispatcher) { streamArray(buildActionUrl(host, username, password, ACTION_GET_VOD_CATEGORIES), "VOD categories") { parseVodCategoryElement(it)?.let { c -> onCategory(c) } } }

    suspend fun streamVodItems(
        host: String,
        username: String,
        password: String,
        categoryId: String? = null,
        onItem: suspend (VodItem?) -> Unit,
    ): VodItemScanStats = withContext(ioDispatcher) {
        scanArray(
            buildActionUrl(host, username, password, ACTION_GET_VOD_STREAMS, categoryId = categoryId),
            "VOD items",
            ::parseVodItemElement,
            onItem,
        ).let { VodItemScanStats(it.first, it.second) }
    }

    suspend fun streamSeriesCategories(host: String, username: String, password: String, onCategory: suspend (SeriesCategory) -> Unit): Int =
        withContext(ioDispatcher) { streamArray(buildActionUrl(host, username, password, ACTION_GET_SERIES_CATEGORIES), "series categories") { parseSeriesCategoryElement(it)?.let { c -> onCategory(c) } } }

    suspend fun streamSeriesItems(
        host: String,
        username: String,
        password: String,
        categoryId: String? = null,
        onItem: suspend (SeriesItem?) -> Unit,
    ): SeriesItemScanStats = withContext(ioDispatcher) {
        scanArray(
            buildActionUrl(host, username, password, ACTION_GET_SERIES, categoryId = categoryId),
            "series items",
            ::parseSeriesItemElement,
            onItem,
        ).let { SeriesItemScanStats(it.first, it.second) }
    }

    suspend fun fetchVodDetails(host: String, username: String, password: String, vodId: Int): VodDetails? = withContext(ioDispatcher) {
        fetchObject(buildActionUrl(host, username, password, ACTION_GET_VOD_INFO, vodId, "vod_id"), "VOD info")?.let { parseVodDetailsElement(it, vodId) }
    }

    suspend fun fetchSeriesInfo(host: String, username: String, password: String, seriesId: Int): SeriesInfo? = withContext(ioDispatcher) {
        val obj = fetchObject(buildActionUrl(host, username, password, ACTION_GET_SERIES_INFO, seriesId), "series info") ?: return@withContext null
        SeriesInfo(seriesId = seriesId, episodes = parseSeriesInfoEpisodes(obj, seriesId).episodes.filterNotNull())
    }

    suspend fun streamSeriesEpisodes(host: String, username: String, password: String, seriesId: Int, onEpisode: suspend (SeriesEpisode?) -> Unit): SeriesEpisodeScanStats =
        withContext(ioDispatcher) {
            var total = 0; var invalid = 0
            val response = fetchObject(buildActionUrl(host, username, password, ACTION_GET_SERIES_INFO, seriesId), "series info")
                ?: return@withContext SeriesEpisodeScanStats(0, 0, false)
            val payload = parseSeriesInfoEpisodes(response, seriesId)
            if (!payload.isAuthoritative) return@withContext SeriesEpisodeScanStats(0, 0, false)
            payload.episodes
                .forEach { ep -> total++; if (ep == null) invalid++; onEpisode(ep) }
            SeriesEpisodeScanStats(total, invalid, true)
        }

    internal fun buildActionUrl(
        host: String,
        username: String,
        password: String,
        action: String,
        id: Int? = null,
        idParam: String = "series_id",
        categoryId: String? = null,
    ): HttpUrl? {
        val base = RemoteConfig.normalizeHostUrl(host)?.toHttpUrlOrNull() ?: return null
        return base.newBuilder().addPathSegment("player_api.php")
            .addQueryParameter("username", username.trim())
            .addQueryParameter("password", password.trim())
            .addQueryParameter("action", action)
            .apply {
                if (id != null) addQueryParameter(idParam, id.toString())
                categoryId?.trim()?.takeIf { it.isNotBlank() }?.let { addQueryParameter("category_id", it) }
            }
            .build()
    }

    private suspend fun <T> scanArray(url: HttpUrl?, label: String, parser: (JsonElement) -> T?, onItem: suspend (T?) -> Unit): Pair<Int, Int> {
        var total = 0; var invalid = 0
        streamArray(url, label) { element -> total++; val item = parser(element); if (item == null) invalid++; onItem(item) }
        return total to invalid
    }

    private suspend fun streamArray(url: HttpUrl?, label: String, onItem: suspend (JsonElement) -> Unit): Int {
        val safeUrl = url ?: throw IOException("Invalid Xtream host for $label")
        val request = Request.Builder().url(safeUrl).get().header("Accept", "application/json").build()
        var count = 0
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for ${safeUrl.encodedPath}")
            val body = response.body ?: throw IOException("Empty response body for ${safeUrl.encodedPath}")
            body.byteStream().use { input ->
                JsonReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                    if (reader.peek() != JsonToken.BEGIN_ARRAY) throw IOException("Expected JSON array for ${safeUrl.encodedPath}")
                    reader.beginArray(); while (reader.hasNext()) { onItem(reader.readJsonElement()); count++ }; reader.endArray()
                }
            }
        }
        return count
    }

    private suspend fun fetchObject(url: HttpUrl?, label: String): JsonObject? {
        val safeUrl = url ?: throw IOException("Invalid Xtream host for $label")
        val request = Request.Builder().url(safeUrl).get().header("Accept", "application/json").build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for ${safeUrl.encodedPath}")
            val body = response.body ?: throw IOException("Empty response body for ${safeUrl.encodedPath}")
            body.byteStream().use { input ->
                JsonReader(InputStreamReader(input, Charsets.UTF_8)).use { reader -> return reader.readJsonElement() as? JsonObject }
            }
        }
    }

    internal fun parseCategory(element: JsonElement): LiveCategory? = parseLiveCategory(element)
    internal fun parseChannel(element: JsonElement): LiveChannel? = parseLiveChannel(element)
    internal fun parseVodCategory(element: JsonElement): VodCategory? = parseVodCategoryElement(element)
    internal fun parseVodItem(element: JsonElement): VodItem? = parseVodItemElement(element)
    internal fun parseSeriesCategory(element: JsonElement): SeriesCategory? = parseSeriesCategoryElement(element)
    internal fun parseSeriesItem(element: JsonElement): SeriesItem? = parseSeriesItemElement(element)
    internal fun parseSeriesEpisode(element: JsonElement, fallbackSeriesId: Int? = null): SeriesEpisode? = parseSeriesEpisodeElement(element, fallbackSeriesId)
    internal fun isAuthoritativeSeriesEpisodePayload(element: JsonElement): Boolean =
        parseSeriesInfoEpisodes(element).isAuthoritative

    companion object {
        const val ACTION_GET_LIVE_CATEGORIES = "get_live_categories"
        const val ACTION_GET_LIVE_STREAMS = "get_live_streams"
        const val ACTION_GET_VOD_CATEGORIES = "get_vod_categories"
        const val ACTION_GET_VOD_STREAMS = "get_vod_streams"
        const val ACTION_GET_VOD_INFO = "get_vod_info"
        const val ACTION_GET_SERIES_CATEGORIES = "get_series_categories"
        const val ACTION_GET_SERIES = "get_series"
        const val ACTION_GET_SERIES_INFO = "get_series_info"
    }
}

data class LiveStreamScanStats(val totalItems: Int, val invalidItems: Int)
data class VodItemScanStats(val totalItems: Int, val invalidItems: Int)
data class SeriesItemScanStats(val totalItems: Int, val invalidItems: Int)
data class SeriesEpisodeScanStats(val totalItems: Int, val invalidItems: Int, val isAuthoritative: Boolean = true)

private data class SeriesEpisodePayload(
    val episodes: List<SeriesEpisode?>,
    val isAuthoritative: Boolean,
)

private fun parseSeriesInfoEpisodes(element: JsonElement, fallbackSeriesId: Int? = null): SeriesEpisodePayload {
    val obj = element as? JsonObject ?: return SeriesEpisodePayload(emptyList(), false)
    val episodesValue = obj["episodes"] ?: return SeriesEpisodePayload(emptyList(), false)
    val episodesObj = episodesValue as? JsonObject ?: return SeriesEpisodePayload(emptyList(), false)
    val out = mutableListOf<SeriesEpisode?>()
    var malformedSeason = false
    var malformedEpisode = false
    for ((seasonKey, value) in episodesObj) {
        val arr = value as? kotlinx.serialization.json.JsonArray
        if (arr == null) {
            malformedSeason = true
            continue
        }
        for (item in arr) {
            val epObj = item as? JsonObject
            val merged = if (epObj != null && epObj["season"] == null) {
                JsonObject(epObj + ("season" to kotlinx.serialization.json.JsonPrimitive(seasonKey.toIntOrNull() ?: 0)))
            } else item
            val parsed = parseSeriesEpisodeElement(merged, fallbackSeriesId ?: obj["series_id"].asIntValue())
            if (parsed == null) malformedEpisode = true
            out += if (fallbackSeriesId != null && parsed != null) parsed.copy(seriesId = fallbackSeriesId) else parsed
        }
    }
    val hasValidEpisode = out.any { it != null }
    return SeriesEpisodePayload(out, !malformedSeason && !malformedEpisode && (episodesObj.isEmpty() || hasValidEpisode))
}

internal fun parseVodDetailsElement(element: JsonElement, fallbackVodId: Int): VodDetails? {
    val obj = element as? JsonObject ?: return null
    val info = obj["info"] as? JsonObject
    val movieData = obj["movie_data"] as? JsonObject
    val id = info?.get("stream_id").asIntValue() ?: movieData?.get("stream_id").asIntValue() ?: obj["stream_id"].asIntValue() ?: fallbackVodId
    val name = info?.get("name").asStringValue()?.cleanString()
        ?: movieData?.get("name").asStringValue()?.cleanString()
        ?: obj["name"].asStringValue()?.cleanString()
        ?: return null
    return VodDetails(
        streamId = id,
        title = name,
        plot = info?.get("plot").asStringValue().cleanString() ?: info?.get("description").asStringValue().cleanString(),
        cast = info?.get("cast").asStringValue().cleanString(),
        director = info?.get("director").asStringValue().cleanString(),
        genre = info?.get("genre").asStringValue().cleanString(),
        releaseDate = info?.get("releasedate").asStringValue().cleanString() ?: info?.get("release_date").asStringValue().cleanString(),
        duration = info?.get("duration").asStringValue().cleanString(),
        rating = info?.get("rating").asStringValue().cleanString(),
        streamIcon = info?.get("movie_image").asStringValue().cleanString() ?: info?.get("cover_big").asStringValue().cleanString(),
        containerExtension = movieData?.get("container_extension").asStringValue().cleanString(),
        youtubeTrailer = info?.get("youtube_trailer").asStringValue().cleanString(),
    )
}
