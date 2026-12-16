package com.streamflow.iptv.data.remote

import com.streamflow.iptv.domain.model.LiveCategory
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.domain.model.SeriesCategory
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.domain.model.SeriesItem
import com.streamflow.iptv.domain.model.VodCategory
import com.streamflow.iptv.domain.model.VodItem
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

internal fun parseLiveCategory(element: JsonElement): LiveCategory? {
    val obj = element as? JsonObject ?: return null
    val id = obj["category_id"].asStringValue()?.trim().orEmpty()
    if (id.isBlank()) return null
    val name = obj["category_name"].asStringValue()?.trim().takeUnless { it.isNullOrBlank() } ?: id
    return LiveCategory(categoryId = id, categoryName = name, parentId = obj["parent_id"].asIntValue())
}

internal fun parseLiveChannel(element: JsonElement): LiveChannel? {
    val obj = element as? JsonObject ?: return null
    val streamId = obj["stream_id"].asIntValue() ?: return null
    val name = obj["name"].asStringValue()?.cleanString() ?: return null
    return LiveChannel(
        streamId = streamId,
        categoryId = obj["category_id"].asStringValue()?.cleanString() ?: "0",
        name = name,
        streamIcon = obj["stream_icon"].asStringValue().cleanString(),
        epgChannelId = obj["epg_channel_id"].asStringValue().cleanString(),
        streamType = obj["stream_type"].asStringValue().cleanString(),
        containerExtension = obj["container_extension"].asStringValue().cleanString(),
        tvArchive = obj["tv_archive"].asIntValue(),
        directSource = obj["direct_source"].asStringValue().cleanString(),
        addedEpochSeconds = obj["added"].asLongValue(),
        customSid = obj["custom_sid"].asStringValue().cleanString(),
        number = obj["num"].asIntValue(),
    )
}

internal fun parseVodCategoryElement(element: JsonElement): VodCategory? {
    val obj = element as? JsonObject ?: return null
    val id = obj["category_id"].asStringValue()?.trim().orEmpty()
    if (id.isBlank()) return null
    val name = obj["category_name"].asStringValue()?.trim().takeUnless { it.isNullOrBlank() } ?: id
    return VodCategory(categoryId = id, categoryName = name, parentId = obj["parent_id"].asIntValue())
}

internal fun parseVodItemElement(element: JsonElement): VodItem? {
    val obj = element as? JsonObject ?: return null
    val streamId = obj["stream_id"].asIntValue() ?: return null
    val name = obj["name"].asStringValue()?.cleanString() ?: return null
    return VodItem(
        streamId = streamId,
        categoryId = obj["category_id"].asStringValue()?.cleanString() ?: "0",
        name = name,
        streamIcon = obj["stream_icon"].asStringValue().cleanString(),
        rating = obj["rating"].asStringValue().cleanString(),
        containerExtension = obj["container_extension"].asStringValue().cleanString(),
        addedEpochSeconds = obj["added"].asLongValue(),
        youtubeTrailer = obj["youtube_trailer"].asStringValue().cleanString() ?: obj["trailer"].asStringValue().cleanString(),
    )
}

internal fun parseSeriesCategoryElement(element: JsonElement): SeriesCategory? {
    val obj = element as? JsonObject ?: return null
    val id = obj["category_id"].asStringValue()?.trim().orEmpty()
    if (id.isBlank()) return null
    val name = obj["category_name"].asStringValue()?.trim().takeUnless { it.isNullOrBlank() } ?: id
    return SeriesCategory(categoryId = id, categoryName = name, parentId = obj["parent_id"].asIntValue())
}

internal fun parseSeriesItemElement(element: JsonElement): SeriesItem? {
    val obj = element as? JsonObject ?: return null
    val seriesId = obj["series_id"].asIntValue() ?: return null
    val name = obj["name"].asStringValue()?.cleanString() ?: return null
    return SeriesItem(
        seriesId = seriesId,
        categoryId = obj["category_id"].asStringValue()?.cleanString() ?: "0",
        name = name,
        cover = obj["cover"].asStringValue().cleanString(),
        plot = obj["plot"].asStringValue().cleanString(),
        cast = obj["cast"].asStringValue().cleanString(),
        director = obj["director"].asStringValue().cleanString(),
        genre = obj["genre"].asStringValue().cleanString(),
        releaseDate = obj["releaseDate"].asStringValue().cleanString() ?: obj["release_date"].asStringValue().cleanString(),
        rating = obj["rating"].asStringValue().cleanString(),
        youtubeTrailer = obj["youtube_trailer"].asStringValue().cleanString(),
        lastModifiedEpochMs = obj["last_modified"].asLongValue()?.let { it * 1000 } ?: obj["last_modified_epoch_ms"].asLongValue(),
    )
}

internal fun parseSeriesEpisodeElement(element: JsonElement, fallbackSeriesId: Int? = null): SeriesEpisode? {
    val obj = element as? JsonObject ?: return null
    val seriesId = fallbackSeriesId ?: obj["series_id"].asIntValue() ?: return null
    val episodeId = obj["id"].asIntValue() ?: obj["episode_id"].asIntValue() ?: return null
    val season = obj["season"].asIntValue() ?: obj["season_number"].asIntValue() ?: return null
    val episodeNum = obj["episode_num"].asIntValue() ?: obj["episode"].asIntValue() ?: return null
    val title = obj["title"].asStringValue()?.cleanString() ?: "Episode $episodeNum"
    return SeriesEpisode(
        seriesId = seriesId,
        episodeId = episodeId,
        season = season,
        episodeNum = episodeNum,
        title = title,
        containerExtension = obj["container_extension"].asStringValue().cleanString(),
        plot = obj["plot"].asStringValue().cleanString() ?: obj["info"].asObjectString("plot"),
        duration = obj["duration"].asStringValue().cleanString() ?: obj["info"].asObjectString("duration"),
        rating = obj["rating"].asStringValue().cleanString() ?: obj["info"].asObjectString("rating"),
    )
}

private fun JsonElement?.asObjectString(key: String): String? {
    val obj = this as? JsonObject ?: return null
    return obj[key].asStringValue().cleanString()
}
