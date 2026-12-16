package com.streamflow.iptv.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.map
import com.streamflow.iptv.data.local.AppDatabase
import com.streamflow.iptv.data.local.entity.SeriesEntity
import com.streamflow.iptv.data.local.entity.SeriesEpisodeEntity
import com.streamflow.iptv.domain.model.SeriesCategory
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.domain.model.SeriesItem
import com.streamflow.iptv.domain.repository.SeriesCatalogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomSeriesCatalogRepository(
    private val database: AppDatabase,
) : SeriesCatalogRepository {
    private val categoryDao = database.seriesCategoryDao()
    private val seriesDao = database.seriesDao()
    private val episodeDao = database.seriesEpisodeDao()

    override fun observeCategories(): Flow<List<SeriesCategory>> =
        categoryDao.observeAll().map { rows -> rows.map { it.toDomain() } }.distinctUntilChanged()

    override fun pagingSeries(categoryId: String?, query: String): Flow<PagingData<SeriesItem>> {
        val ftsQuery = query.toFtsQuery()
        return Pager(PAGING_CONFIG) { source(categoryId, ftsQuery) }.flow.map { paging -> paging.map { it.toDomain() } }
    }

    override fun episodesForSeries(seriesId: Int): Flow<List<SeriesEpisode>> =
        episodeDao.observeBySeries(seriesId).map { rows -> rows.map { it.toDomain() } }.distinctUntilChanged()

    private fun source(categoryId: String?, ftsQuery: String): PagingSource<Int, SeriesEntity> = when {
        ftsQuery.isNotBlank() && !categoryId.isNullOrBlank() -> seriesDao.searchByNameInCategory(ftsQuery, categoryId)
        ftsQuery.isNotBlank() -> seriesDao.searchByName(ftsQuery)
        categoryId.isNullOrBlank() -> seriesDao.pagingAll()
        else -> seriesDao.pagingByCategory(categoryId)
    }
}

private val PAGING_CONFIG = PagingConfig(pageSize = 30, prefetchDistance = 60, enablePlaceholders = false)

private fun String.toFtsQuery(): String {
    val tokens = trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.isEmpty()) return ""
    return tokens.joinToString(" AND ") { token -> "\"${token.replace("\"", "\"\"") }*\"" }
}

private fun com.streamflow.iptv.data.local.entity.SeriesCategoryEntity.toDomain() =
    SeriesCategory(categoryId, categoryName, parentId)

private fun SeriesEntity.toDomain() = SeriesItem(
    seriesId, categoryId, name, cover, plot, cast, director, genre, releaseDate, rating, youtubeTrailer, lastModifiedEpochMs,
)

private fun SeriesEpisodeEntity.toDomain() = SeriesEpisode(
    seriesId, episodeId, season, episodeNum, title, containerExtension, plot, duration, rating,
)
