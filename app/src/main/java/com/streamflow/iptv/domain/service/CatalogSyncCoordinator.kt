package com.streamflow.iptv.domain.service

enum class CatalogSection { LIVE, VOD, SERIES }

data class CatalogCredentials(
    val host: String,
    val username: String,
    val password: String,
)

sealed class CatalogSyncOutcome {
    data class Success(
        val categoriesUpserted: Int = 0,
        val categoriesDeleted: Int = 0,
        val itemsUpserted: Int = 0,
        val itemsDeleted: Int = 0,
    ) : CatalogSyncOutcome()

    data class Failure(val message: String) : CatalogSyncOutcome()
}

val CatalogSyncOutcome.failureMessage: String?
    get() = (this as? CatalogSyncOutcome.Failure)?.message

interface CatalogSyncCoordinator {
    suspend fun syncCategories(credentials: CatalogCredentials, section: CatalogSection): CatalogSyncOutcome

    suspend fun loadCategoryItems(
        credentials: CatalogCredentials,
        section: CatalogSection,
        categoryId: String?,
    ): CatalogSyncOutcome

    suspend fun loadSeriesEpisodes(credentials: CatalogCredentials, seriesId: Int): CatalogSyncOutcome
}

interface CatalogCredentialsProvider {
    fun current(): CatalogCredentials?
}

object NoOpCatalogSyncCoordinator : CatalogSyncCoordinator {
    override suspend fun syncCategories(
        credentials: CatalogCredentials,
        section: CatalogSection,
    ): CatalogSyncOutcome = CatalogSyncOutcome.Success()

    override suspend fun loadCategoryItems(
        credentials: CatalogCredentials,
        section: CatalogSection,
        categoryId: String?,
    ): CatalogSyncOutcome = CatalogSyncOutcome.Success()

    override suspend fun loadSeriesEpisodes(
        credentials: CatalogCredentials,
        seriesId: Int,
    ): CatalogSyncOutcome = CatalogSyncOutcome.Success()
}
