package com.streamflow.iptv.ui.session

import com.streamflow.iptv.domain.service.CatalogCredentialsProvider
import com.streamflow.iptv.domain.service.CatalogSection
import com.streamflow.iptv.domain.service.CatalogSyncCoordinator
import com.streamflow.iptv.domain.service.CatalogSyncOutcome
import com.streamflow.iptv.domain.service.NoOpCatalogSyncCoordinator

/**
 * Thin UI-facing wrapper around the domain catalog coordinator. It never touches Room and
 * keeps cached rows visible when a network load fails.
 */
class CatalogNetworkLoader(
    private val section: CatalogSection,
    private val coordinator: CatalogSyncCoordinator = NoOpCatalogSyncCoordinator,
    private val credentialsProvider: CatalogCredentialsProvider = CatalogSessionCredentialsProvider,
) {
    suspend fun refreshCategories(): CatalogSyncOutcome {
        val credentials = credentialsProvider.current()
            ?: return CatalogSyncOutcome.Failure("Connect to a server before refreshing catalogs.")
        return coordinator.syncCategories(credentials, section)
    }

    suspend fun loadCategoryItems(categoryId: String?): CatalogSyncOutcome {
        val credentials = credentialsProvider.current() ?: return CatalogSyncOutcome.Success()
        return coordinator.loadCategoryItems(credentials, section, categoryId)
    }

    suspend fun loadSeriesEpisodes(seriesId: Int): CatalogSyncOutcome {
        val credentials = credentialsProvider.current() ?: return CatalogSyncOutcome.Success()
        return coordinator.loadSeriesEpisodes(credentials, seriesId)
    }
}
