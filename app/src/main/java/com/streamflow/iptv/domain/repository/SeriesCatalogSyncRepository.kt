package com.streamflow.iptv.domain.repository

import com.streamflow.iptv.domain.model.SeriesSyncResult

interface SeriesCatalogSyncRepository {
    suspend fun syncSeriesCatalog(
        host: String,
        username: String,
        password: String,
        batchSize: Int = 250,
        seriesIdsForEpisodeSync: List<Int> = emptyList(),
    ): SeriesSyncResult
}
