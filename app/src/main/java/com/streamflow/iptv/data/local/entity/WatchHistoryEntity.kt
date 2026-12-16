package com.streamflow.iptv.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "watch_history",
    primaryKeys = ["content_type", "item_kind", "stream_id"],
    indices = [Index(value = ["last_watched_epoch_ms"])],
)
data class WatchHistoryEntity(
    @ColumnInfo(name = "content_type")
    val contentType: String = "LIVE",
    @ColumnInfo(name = "item_kind")
    val itemKind: String = "LIVE",
    @ColumnInfo(name = "stream_id")
    val streamId: Int,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "image_url")
    val imageUrl: String? = null,
    @ColumnInfo(name = "category_id")
    val categoryId: String? = null,
    @ColumnInfo(name = "container_extension")
    val containerExtension: String? = null,
    @ColumnInfo(name = "series_id")
    val seriesId: Int? = null,
    @ColumnInfo(name = "season")
    val season: Int? = null,
    @ColumnInfo(name = "episode_num")
    val episodeNum: Int? = null,
    @ColumnInfo(name = "last_watched_epoch_ms")
    val lastWatchedEpochMs: Long,
    @ColumnInfo(name = "last_position_ms")
    val lastPositionMs: Long = 0L,
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long = 0L,
)
