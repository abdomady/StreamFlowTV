package com.streamflow.iptv.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.streamflow.iptv.data.local.entity.VodCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VodCategoryDao {

    @Query(
        """
        SELECT * FROM vod_categories
        ORDER BY sort_order ASC, category_name COLLATE NOCASE ASC, category_id ASC
        """,
    )
    fun observeAll(): Flow<List<VodCategoryEntity>>

    @Query("SELECT category_id FROM vod_categories")
    suspend fun getAllIds(): List<String>

    @Upsert
    suspend fun upsertAll(categories: List<VodCategoryEntity>)

    @Query("DELETE FROM vod_categories WHERE category_id IN (:categoryIds)")
    suspend fun deleteByIds(categoryIds: List<String>)

    @Query("DELETE FROM vod_categories")
    suspend fun clearAll()
}
