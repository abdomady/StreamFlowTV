package com.streamflow.iptv.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.map
import com.streamflow.iptv.data.local.AppDatabase
import com.streamflow.iptv.data.local.entity.VodItemEntity
import com.streamflow.iptv.domain.model.VodCategory
import com.streamflow.iptv.domain.model.VodItem
import com.streamflow.iptv.domain.repository.VodCatalogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomVodCatalogRepository(
    private val database: AppDatabase,
) : VodCatalogRepository {
    private val categoryDao = database.vodCategoryDao()
    private val itemDao = database.vodItemDao()

    override fun observeCategories(): Flow<List<VodCategory>> =
        categoryDao.observeAll().map { rows -> rows.map { it.toDomain() } }.distinctUntilChanged()

    override fun pagingItems(categoryId: String?, query: String): Flow<PagingData<VodItem>> {
        val ftsQuery = query.toFtsQuery()
        return Pager(PAGING_CONFIG) { source(categoryId, ftsQuery) }.flow.map { paging -> paging.map { it.toDomain() } }
    }

    private fun source(categoryId: String?, ftsQuery: String): PagingSource<Int, VodItemEntity> = when {
        ftsQuery.isNotBlank() && !categoryId.isNullOrBlank() -> itemDao.searchByNameInCategory(ftsQuery, categoryId)
        ftsQuery.isNotBlank() -> itemDao.searchByName(ftsQuery)
        categoryId.isNullOrBlank() -> itemDao.pagingAll()
        else -> itemDao.pagingByCategory(categoryId)
    }
}

private val PAGING_CONFIG = PagingConfig(pageSize = 30, prefetchDistance = 60, enablePlaceholders = false)

private fun String.toFtsQuery(): String {
    val tokens = trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.isEmpty()) return ""
    return tokens.joinToString(" AND ") { token -> "\"${token.replace("\"", "\"\"") }*\"" }
}

private fun com.streamflow.iptv.data.local.entity.VodCategoryEntity.toDomain() =
    VodCategory(categoryId, categoryName, parentId)

private fun VodItemEntity.toDomain() = VodItem(
    streamId = streamId,
    categoryId = categoryId,
    name = name,
    streamIcon = streamIcon,
    rating = rating,
    containerExtension = containerExtension,
    addedEpochSeconds = addedEpochSeconds,
    youtubeTrailer = youtubeTrailer,
)
