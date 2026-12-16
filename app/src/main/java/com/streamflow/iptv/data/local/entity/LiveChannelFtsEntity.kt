package com.streamflow.iptv.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4

@Fts4(contentEntity = LiveChannelEntity::class)
@Entity(tableName = "live_channels_fts")
data class LiveChannelFtsEntity(
    @ColumnInfo(name = "channel_name")
    val channelName: String,
    @ColumnInfo(name = "category_id")
    val categoryId: String,
    @ColumnInfo(name = "epg_channel_id")
    val epgChannelId: String? = null,
)
