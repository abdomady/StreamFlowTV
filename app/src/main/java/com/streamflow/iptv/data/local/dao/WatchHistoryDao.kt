package com.streamflow.iptv.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.streamflow.iptv.data.local.entity.WatchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY last_watched_epoch_ms DESC, item_kind, stream_id DESC")
    fun observeAll(): Flow<List<WatchHistoryEntity>>

    @Query(
        """
        SELECT * FROM watch_history
        WHERE content_type = :contentType AND item_kind = :itemKind AND stream_id = :streamId
        LIMIT 1
        """,
    )
    fun observeByKey(streamId: Int, contentType: String = "LIVE", itemKind: String = "LIVE"): Flow<WatchHistoryEntity?>

    @Upsert
    suspend fun upsert(entity: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE content_type = :contentType AND item_kind = :itemKind AND stream_id = :streamId")
    suspend fun deleteByKey(streamId: Int, contentType: String = "LIVE", itemKind: String = "LIVE")

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()
}
