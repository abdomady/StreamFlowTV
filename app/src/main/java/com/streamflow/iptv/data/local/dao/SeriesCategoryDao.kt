package com.streamflow.iptv.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.streamflow.iptv.data.local.entity.SeriesCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesCategoryDao {

    @Query(
        """
        SELECT * FROM series_categories
        ORDER BY sort_order ASC, category_name COLLATE NOCASE ASC, category_id ASC
        """,
    )
    fun observeAll(): Flow<List<SeriesCategoryEntity>>

    @Query("SELECT category_id FROM series_categories")
    suspend fun getAllIds(): List<String>

    @Upsert
    suspend fun upsertAll(categories: List<SeriesCategoryEntity>)

    @Query("DELETE FROM series_categories WHERE category_id IN (:categoryIds)")
    suspend fun deleteByIds(categoryIds: List<String>)

    @Query("DELETE FROM series_categories")
    suspend fun clearAll()
}
