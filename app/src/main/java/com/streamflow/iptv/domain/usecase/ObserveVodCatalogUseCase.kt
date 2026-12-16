package com.streamflow.iptv.domain.usecase

import androidx.paging.PagingData
import com.streamflow.iptv.domain.model.VodCategory
import com.streamflow.iptv.domain.model.VodItem
import com.streamflow.iptv.domain.repository.VodCatalogRepository
import kotlinx.coroutines.flow.Flow

class ObserveVodCategoriesUseCase(private val repository: VodCatalogRepository) {
    operator fun invoke(): Flow<List<VodCategory>> = repository.observeCategories()
}

class PageVodItemsUseCase(private val repository: VodCatalogRepository) {
    operator fun invoke(categoryId: String?, query: String): Flow<PagingData<VodItem>> =
        repository.pagingItems(categoryId, query)
}
