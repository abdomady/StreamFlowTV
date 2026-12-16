package com.streamflow.iptv.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.streamflow.iptv.data.local.entity.LiveChannelEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LiveChannelDao {

    @Query(
        """
        SELECT * FROM live_channels
        WHERE category_id = :categoryId
        ORDER BY
            CASE WHEN number IS NULL THEN 1 ELSE 0 END,
            number ASC,
            channel_name COLLATE NOCASE ASC,
            stream_id ASC
        """,
    )
    fun pagingByCategory(categoryId: String): PagingSource<Int, LiveChannelEntity>

    @Query(
        """
        SELECT * FROM live_channels
        ORDER BY
            CASE WHEN number IS NULL THEN 1 ELSE 0 END,
            number ASC,
            channel_name COLLATE NOCASE ASC,
            stream_id ASC
        """,
    )
    fun pagingAll(): PagingSource<Int, LiveChannelEntity>

    @Transaction
    @Query(
        """
        SELECT lc.* FROM live_channels AS lc
        JOIN live_channels_fts AS fts ON lc.rowid = fts.rowid
        WHERE live_channels_fts MATCH :ftsQuery
        ORDER BY
            CASE WHEN lc.number IS NULL THEN 1 ELSE 0 END,
            lc.number ASC,
            lc.channel_name COLLATE NOCASE ASC,
            lc.stream_id ASC
        """,
    )
    fun searchByName(ftsQuery: String): PagingSource<Int, LiveChannelEntity>

    @Transaction
    @Query(
        """
        SELECT lc.* FROM live_channels AS lc
        JOIN live_channels_fts AS fts ON lc.rowid = fts.rowid
        WHERE live_channels_fts MATCH :ftsQuery AND lc.category_id = :categoryId
        ORDER BY
            CASE WHEN lc.number IS NULL THEN 1 ELSE 0 END,
            lc.number ASC,
            lc.channel_name COLLATE NOCASE ASC,
            lc.stream_id ASC
        """,
    )
    fun searchByNameInCategory(
        ftsQuery: String,
        categoryId: String,
    ): PagingSource<Int, LiveChannelEntity>

    @Query("SELECT * FROM live_channels WHERE stream_id = :streamId LIMIT 1")
    fun observeByStreamId(streamId: Int): Flow<LiveChannelEntity?>

    @Query("SELECT * FROM live_channels WHERE stream_id = :streamId LIMIT 1")
    suspend fun getByStreamId(streamId: Int): LiveChannelEntity?

    @Query("SELECT stream_id FROM live_channels")
    suspend fun getAllIds(): List<Int>

    @Query("SELECT stream_id FROM live_channels WHERE category_id = :categoryId")
    suspend fun getIdsByCategory(categoryId: String): List<Int>

    @Upsert
    suspend fun upsertAll(channels: List<LiveChannelEntity>)

    @Query("DELETE FROM live_channels WHERE stream_id IN (:streamIds)")
    suspend fun deleteByIds(streamIds: List<Int>)

    @Query("DELETE FROM live_channels")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM live_channels")
    suspend fun count(): Int
}
