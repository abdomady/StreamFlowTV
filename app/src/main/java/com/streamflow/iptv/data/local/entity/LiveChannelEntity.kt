package com.streamflow.iptv.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "live_channels",
    indices = [
        Index(value = ["category_id", "channel_name"]),
        Index(value = ["category_id", "stream_id"]),
        Index(value = ["added_epoch_seconds"]),
    ],
)
data class LiveChannelEntity(
    @PrimaryKey
    @ColumnInfo(name = "stream_id")
    val streamId: Int,
    @ColumnInfo(name = "category_id")
    val categoryId: String,
    @ColumnInfo(name = "channel_name")
    val channelName: String,
    @ColumnInfo(name = "stream_icon")
    val streamIcon: String? = null,
    @ColumnInfo(name = "epg_channel_id")
    val epgChannelId: String? = null,
    @ColumnInfo(name = "stream_type")
    val streamType: String? = null,
    @ColumnInfo(name = "container_extension")
    val containerExtension: String? = null,
    @ColumnInfo(name = "tv_archive")
    val tvArchive: Int? = null,
    @ColumnInfo(name = "direct_source")
    val directSource: String? = null,
    @ColumnInfo(name = "added_epoch_seconds")
    val addedEpochSeconds: Long? = null,
    @ColumnInfo(name = "custom_sid")
    val customSid: String? = null,
    @ColumnInfo(name = "number")
    val number: Int? = null,
)
