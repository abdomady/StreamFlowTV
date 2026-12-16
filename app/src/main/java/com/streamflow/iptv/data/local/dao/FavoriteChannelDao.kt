package com.streamflow.iptv.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.streamflow.iptv.data.local.entity.FavoriteChannelEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteChannelDao {
    @Query("SELECT * FROM favorites ORDER BY updated_at_epoch_ms DESC, item_kind, stream_id DESC")
    fun observeAll(): Flow<List<FavoriteChannelEntity>>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM favorites
            WHERE content_type = :contentType AND item_kind = :itemKind AND stream_id = :streamId
        )
        """,
    )
    fun observeIsFavorite(streamId: Int, contentType: String = "LIVE", itemKind: String = "LIVE"): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: FavoriteChannelEntity): Long

    @Query("DELETE FROM favorites WHERE content_type = :contentType AND item_kind = :itemKind AND stream_id = :streamId")
    suspend fun deleteByKey(streamId: Int, contentType: String = "LIVE", itemKind: String = "LIVE"): Int

    @Transaction
    suspend fun toggleFavorite(
        streamId: Int,
        nowEpochMs: Long,
        contentType: String = "LIVE",
        itemKind: String = "LIVE",
        title: String,
        imageUrl: String? = null,
        categoryId: String? = null,
        containerExtension: String? = null,
        seriesId: Int? = null,
        season: Int? = null,
        episodeNum: Int? = null,
    ) {
        if (deleteByKey(streamId, contentType, itemKind) == 0) {
            insertIgnore(
                FavoriteChannelEntity(
                    contentType = contentType,
                    itemKind = itemKind,
                    streamId = streamId,
                    title = title,
                    imageUrl = imageUrl,
                    categoryId = categoryId,
                    containerExtension = containerExtension,
                    seriesId = seriesId,
                    season = season,
                    episodeNum = episodeNum,
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs,
                ),
            )
        }
    }

    @Query("DELETE FROM favorites")
    suspend fun clearAll()
}
