package com.streamflow.iptv.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.map
import com.streamflow.iptv.data.local.AppDatabase
import com.streamflow.iptv.data.local.entity.LiveChannelEntity
import com.streamflow.iptv.domain.model.LiveCategory
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.domain.repository.LiveCatalogReadRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomLiveCatalogReadRepository(
    private val database: AppDatabase,
) : LiveCatalogReadRepository {

    private val categoryDao = database.liveCategoryDao()
    private val channelDao = database.liveChannelDao()
    private val favoriteDao = database.favoriteChannelDao()
    private val historyDao = database.watchHistoryDao()

    override fun observeCategories(): Flow<List<LiveCategory>> =
        categoryDao.observeAll()
            .map { rows -> rows.map { it.toDomain() } }
            .distinctUntilChanged()

    override fun pagingChannels(categoryId: String?, query: String): Flow<PagingData<LiveChannel>> {
        val ftsQuery = query.toFtsQuery()
        return Pager(PAGING_CONFIG) {
            channelPagingSource(categoryId, ftsQuery)
        }.flow.map { paging -> paging.map { it.toDomain() } }
    }

    override fun observeFavoriteStreamIds(): Flow<Set<Int>> =
        favoriteDao.observeAll()
            .map { rows -> rows.filter { it.contentType == "LIVE" }.map { it.streamId }.toSet() }
            .distinctUntilChanged()

    override fun observeRecentStreamIds(limit: Int): Flow<Set<Int>> =
        historyDao.observeAll()
            .map { rows -> rows.filter { it.contentType == "LIVE" }.take(limit).map { it.streamId }.toSet() }
            .distinctUntilChanged()

    private fun channelPagingSource(
        categoryId: String?,
        ftsQuery: String,
    ): PagingSource<Int, LiveChannelEntity> = when {
        ftsQuery.isNotBlank() && !categoryId.isNullOrBlank() ->
            channelDao.searchByNameInCategory(ftsQuery, categoryId)
        ftsQuery.isNotBlank() -> channelDao.searchByName(ftsQuery)
        categoryId.isNullOrBlank() -> channelDao.pagingAll()
        else -> channelDao.pagingByCategory(categoryId)
    }

    private fun String.toFtsQuery(): String {
        val tokens = trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" AND ") { token ->
            val escaped = token.replace("\"", "\"\"")
            "\"$escaped*\""
        }
    }

    private companion object {
        val PAGING_CONFIG = PagingConfig(
            pageSize = 30,
            prefetchDistance = 60,
            enablePlaceholders = false,
        )
    }
}
