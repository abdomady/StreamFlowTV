package com.streamflow.iptv.domain.repository

import androidx.paging.PagingData
import com.streamflow.iptv.domain.model.SeriesCategory
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.domain.model.SeriesItem
import kotlinx.coroutines.flow.Flow

interface SeriesCatalogRepository {
    fun observeCategories(): Flow<List<SeriesCategory>>

    fun pagingSeries(categoryId: String?, query: String): Flow<PagingData<SeriesItem>>

    fun episodesForSeries(seriesId: Int): Flow<List<SeriesEpisode>>
}
