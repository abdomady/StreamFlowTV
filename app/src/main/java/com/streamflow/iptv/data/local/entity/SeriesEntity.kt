package com.streamflow.iptv.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "series",
    indices = [
        Index(value = ["category_id", "name"]),
        Index(value = ["category_id", "series_id"]),
    ],
)
data class SeriesEntity(
    @PrimaryKey
    @ColumnInfo(name = "series_id")
    val seriesId: Int,
    @ColumnInfo(name = "category_id")
    val categoryId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "cover")
    val cover: String? = null,
    @ColumnInfo(name = "plot")
    val plot: String? = null,
    @ColumnInfo(name = "cast")
    val cast: String? = null,
    @ColumnInfo(name = "director")
    val director: String? = null,
    @ColumnInfo(name = "genre")
    val genre: String? = null,
    @ColumnInfo(name = "release_date")
    val releaseDate: String? = null,
    @ColumnInfo(name = "rating")
    val rating: String? = null,
    @ColumnInfo(name = "youtube_trailer")
    val youtubeTrailer: String? = null,
    @ColumnInfo(name = "last_modified_epoch_ms")
    val lastModifiedEpochMs: Long? = null,
)
