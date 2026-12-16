package com.streamflow.iptv.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.streamflow.iptv.data.local.entity.LiveCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LiveCategoryDao {

    @Query(
        """
        SELECT * FROM live_categories
        ORDER BY sort_order ASC, category_name COLLATE NOCASE ASC, category_id ASC
        """,
    )
    fun observeAll(): Flow<List<LiveCategoryEntity>>

    @Query(
        """
        SELECT * FROM live_categories
        ORDER BY sort_order ASC, category_name COLLATE NOCASE ASC, category_id ASC
        """,
    )
    fun pagingAll(): PagingSource<Int, LiveCategoryEntity>

    @Query("SELECT category_id FROM live_categories")
    suspend fun getAllIds(): List<String>

    @Upsert
    suspend fun upsertAll(categories: List<LiveCategoryEntity>)

    @Query("DELETE FROM live_categories WHERE category_id IN (:categoryIds)")
    suspend fun deleteByIds(categoryIds: List<String>)

    @Query("DELETE FROM live_categories")
    suspend fun clearAll()
}
