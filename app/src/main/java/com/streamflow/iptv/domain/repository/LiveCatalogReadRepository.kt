package com.streamflow.iptv.domain.repository

import androidx.paging.PagingData
import com.streamflow.iptv.domain.model.LiveCategory
import com.streamflow.iptv.domain.model.LiveChannel
import kotlinx.coroutines.flow.Flow

interface LiveCatalogReadRepository {
    fun observeCategories(): Flow<List<LiveCategory>>

    fun pagingChannels(categoryId: String?, query: String): Flow<PagingData<LiveChannel>>

    fun observeFavoriteStreamIds(): Flow<Set<Int>>

    fun observeRecentStreamIds(limit: Int = 20): Flow<Set<Int>>
}
