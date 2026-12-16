package com.streamflow.iptv.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4

@Fts4(contentEntity = VodItemEntity::class)
@Entity(tableName = "vod_items_fts")
data class VodItemFtsEntity(
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "category_id")
    val categoryId: String,
)
