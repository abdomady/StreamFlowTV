package com.streamflow.iptv.domain.model

enum class LibraryItemKind(val storageKey: String) {
    LIVE("LIVE"),
    VOD("VOD"),
    SERIES("SERIES"),
    SERIES_EPISODE("SERIES_EPISODE"),

    ;

    companion object {
        fun fromStorageKey(raw: String?): LibraryItemKind =
            entries.firstOrNull { it.storageKey == raw?.trim()?.uppercase() } ?: LIVE
    }
}

data class LibraryKey(
    val contentType: ContentType,
    val itemKind: LibraryItemKind,
    val streamId: Int,
)

data class LibraryItem(
    val key: LibraryKey,
    val title: String,
    val imageUrl: String? = null,
    val categoryId: String? = null,
    val containerExtension: String? = null,
    val seriesId: Int? = null,
    val season: Int? = null,
    val episodeNum: Int? = null,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
)

data class PlaybackHistory(
    val item: LibraryItem,
    val nowEpochMs: Long,
)
