package com.streamflow.iptv.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "series_episodes",
    primaryKeys = ["series_id", "season", "episode_num"],
    indices = [
        Index(value = ["series_id", "season", "episode_num"]),
        Index(value = ["episode_id"]),
    ],
)
data class SeriesEpisodeEntity(
    @ColumnInfo(name = "series_id")
    val seriesId: Int,
    @ColumnInfo(name = "season")
    val season: Int,
    @ColumnInfo(name = "episode_num")
    val episodeNum: Int,
    @ColumnInfo(name = "episode_id")
    val episodeId: Int,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "container_extension")
    val containerExtension: String? = null,
    @ColumnInfo(name = "plot")
    val plot: String? = null,
    @ColumnInfo(name = "duration")
    val duration: String? = null,
    @ColumnInfo(name = "rating")
    val rating: String? = null,
)
