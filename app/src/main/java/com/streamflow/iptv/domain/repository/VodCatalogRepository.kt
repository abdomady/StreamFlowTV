package com.streamflow.iptv.domain.repository

import androidx.paging.PagingData
import com.streamflow.iptv.domain.model.VodCategory
import com.streamflow.iptv.domain.model.VodItem
import kotlinx.coroutines.flow.Flow

interface VodCatalogRepository {
    fun observeCategories(): Flow<List<VodCategory>>

    fun pagingItems(categoryId: String?, query: String): Flow<PagingData<VodItem>>
}

interface VodCatalogSyncRepository {
    suspend fun syncVodCatalog(
        host: String,
        username: String,
        password: String,
        batchSize: Int = 250,
    ): com.streamflow.iptv.domain.model.VodSyncResult
}
