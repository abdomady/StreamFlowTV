package com.streamflow.iptv.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.streamflow.iptv.data.local.entity.VodItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VodItemDao {

    @Query(
        """
        SELECT * FROM vod_items
        WHERE category_id = :categoryId
        ORDER BY name COLLATE NOCASE ASC, stream_id ASC
        """,
    )
    fun pagingByCategory(categoryId: String): PagingSource<Int, VodItemEntity>

    @Query("SELECT * FROM vod_items ORDER BY name COLLATE NOCASE ASC, stream_id ASC")
    fun pagingAll(): PagingSource<Int, VodItemEntity>

    @Transaction
    @Query(
        """
        SELECT vi.* FROM vod_items AS vi
        JOIN vod_items_fts AS fts ON vi.rowid = fts.rowid
        WHERE vod_items_fts MATCH :ftsQuery
        ORDER BY vi.name COLLATE NOCASE ASC, vi.stream_id ASC
        """,
    )
    fun searchByName(ftsQuery: String): PagingSource<Int, VodItemEntity>

    @Transaction
    @Query(
        """
        SELECT vi.* FROM vod_items AS vi
        JOIN vod_items_fts AS fts ON vi.rowid = fts.rowid
        WHERE vod_items_fts MATCH :ftsQuery AND vi.category_id = :categoryId
        ORDER BY vi.name COLLATE NOCASE ASC, vi.stream_id ASC
        """,
    )
    fun searchByNameInCategory(
        ftsQuery: String,
        categoryId: String,
    ): PagingSource<Int, VodItemEntity>

    @Query("SELECT * FROM vod_items WHERE stream_id = :streamId LIMIT 1")
    fun observeByStreamId(streamId: Int): Flow<VodItemEntity?>

    @Query("SELECT stream_id FROM vod_items")
    suspend fun getAllIds(): List<Int>

    @Query("SELECT stream_id FROM vod_items WHERE category_id = :categoryId")
    suspend fun getIdsByCategory(categoryId: String): List<Int>

    @Upsert
    suspend fun upsertAll(items: List<VodItemEntity>)

    @Query("DELETE FROM vod_items WHERE stream_id IN (:streamIds)")
    suspend fun deleteByIds(streamIds: List<Int>)

    @Query("DELETE FROM vod_items")
    suspend fun clearAll()
}
