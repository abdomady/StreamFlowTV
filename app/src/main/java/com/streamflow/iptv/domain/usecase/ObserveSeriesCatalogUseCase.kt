package com.streamflow.iptv.domain.usecase

import androidx.paging.PagingData
import com.streamflow.iptv.domain.model.SeriesCategory
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.domain.model.SeriesItem
import com.streamflow.iptv.domain.repository.SeriesCatalogRepository
import kotlinx.coroutines.flow.Flow

class ObserveSeriesCategoriesUseCase(private val repository: SeriesCatalogRepository) {
    operator fun invoke(): Flow<List<SeriesCategory>> = repository.observeCategories()
}

class PageSeriesItemsUseCase(private val repository: SeriesCatalogRepository) {
    operator fun invoke(categoryId: String?, query: String): Flow<PagingData<SeriesItem>> =
        repository.pagingSeries(categoryId, query)
}

class ObserveSeriesEpisodesUseCase(private val repository: SeriesCatalogRepository) {
    operator fun invoke(seriesId: Int): Flow<List<SeriesEpisode>> = repository.episodesForSeries(seriesId)
}
