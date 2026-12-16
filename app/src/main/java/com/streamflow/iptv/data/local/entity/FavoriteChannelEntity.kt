package com.streamflow.iptv.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "favorites",
    primaryKeys = ["content_type", "item_kind", "stream_id"],
    indices = [Index(value = ["updated_at_epoch_ms"])],
)
data class FavoriteChannelEntity(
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
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)
