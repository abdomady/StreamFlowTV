package com.streamflow.iptv.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.streamflow.iptv.data.local.entity.SeriesEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesDao {

    @Query(
        """
        SELECT * FROM series
        WHERE category_id = :categoryId
        ORDER BY name COLLATE NOCASE ASC, series_id ASC
        """,
    )
    fun pagingByCategory(categoryId: String): PagingSource<Int, SeriesEntity>

    @Query("SELECT * FROM series ORDER BY name COLLATE NOCASE ASC, series_id ASC")
    fun pagingAll(): PagingSource<Int, SeriesEntity>

    @Transaction
    @Query(
        """
        SELECT s.* FROM series AS s
        JOIN series_fts AS fts ON s.rowid = fts.rowid
        WHERE series_fts MATCH :ftsQuery
        ORDER BY s.name COLLATE NOCASE ASC, s.series_id ASC
        """,
    )
    fun searchByName(ftsQuery: String): PagingSource<Int, SeriesEntity>

    @Transaction
    @Query(
        """
        SELECT s.* FROM series AS s
        JOIN series_fts AS fts ON s.rowid = fts.rowid
        WHERE series_fts MATCH :ftsQuery AND s.category_id = :categoryId
        ORDER BY s.name COLLATE NOCASE ASC, s.series_id ASC
        """,
    )
    fun searchByNameInCategory(
        ftsQuery: String,
        categoryId: String,
    ): PagingSource<Int, SeriesEntity>

    @Query("SELECT * FROM series WHERE series_id = :seriesId LIMIT 1")
    fun observeBySeriesId(seriesId: Int): Flow<SeriesEntity?>

    @Query("SELECT series_id FROM series")
    suspend fun getAllIds(): List<Int>

    @Query("SELECT series_id FROM series WHERE category_id = :categoryId")
    suspend fun getIdsByCategory(categoryId: String): List<Int>

    @Upsert
    suspend fun upsertAll(series: List<SeriesEntity>)

    @Query("DELETE FROM series WHERE series_id IN (:seriesIds)")
    suspend fun deleteByIds(seriesIds: List<Int>)

    @Query("DELETE FROM series")
    suspend fun clearAll()
}
