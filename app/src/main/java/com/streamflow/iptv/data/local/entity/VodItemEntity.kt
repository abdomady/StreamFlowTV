package com.streamflow.iptv.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "vod_items",
    indices = [
        Index(value = ["category_id", "name"]),
        Index(value = ["category_id", "stream_id"]),
        Index(value = ["added_epoch_seconds"]),
    ],
)
data class VodItemEntity(
    @PrimaryKey
    @ColumnInfo(name = "stream_id")
    val streamId: Int,
    @ColumnInfo(name = "category_id")
    val categoryId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "stream_icon")
    val streamIcon: String? = null,
    @ColumnInfo(name = "rating")
    val rating: String? = null,
    @ColumnInfo(name = "container_extension")
    val containerExtension: String? = null,
    @ColumnInfo(name = "added_epoch_seconds")
    val addedEpochSeconds: Long? = null,
    @ColumnInfo(name = "youtube_trailer")
    val youtubeTrailer: String? = null,
)
