package com.streamflow.iptv.data.repository

import androidx.room.withTransaction
import com.streamflow.iptv.data.local.AppDatabase
import com.streamflow.iptv.data.local.entity.LiveCategoryEntity
import com.streamflow.iptv.data.local.entity.LiveChannelEntity
import com.streamflow.iptv.data.local.entity.SeriesCategoryEntity
import com.streamflow.iptv.data.local.entity.SeriesEntity
import com.streamflow.iptv.data.local.entity.SeriesEpisodeEntity
import com.streamflow.iptv.data.local.entity.VodCategoryEntity
import com.streamflow.iptv.data.local.entity.VodItemEntity
import com.streamflow.iptv.data.remote.XtreamCatalogService
import com.streamflow.iptv.domain.service.CatalogCredentials
import com.streamflow.iptv.domain.service.CatalogSection
import com.streamflow.iptv.domain.service.CatalogSyncCoordinator
import com.streamflow.iptv.domain.service.CatalogSyncOutcome
import kotlinx.coroutines.CancellationException

/**
 * Category-first catalog loader. Network streaming happens outside Room transactions; each
 * write batch is committed independently so failures preserve previously cached rows.
 */
class OnDemandCatalogSyncRepository(
    private val database: AppDatabase,
    private val catalogService: XtreamCatalogService,
) : CatalogSyncCoordinator {

    override suspend fun syncCategories(
        credentials: CatalogCredentials,
        section: CatalogSection,
    ): CatalogSyncOutcome = runCatchingSync {
        when (section) {
            CatalogSection.LIVE -> syncLiveCategories(credentials)
            CatalogSection.VOD -> syncVodCategories(credentials)
            CatalogSection.SERIES -> syncSeriesCategories(credentials)
        }
    }

    override suspend fun loadCategoryItems(
        credentials: CatalogCredentials,
        section: CatalogSection,
        categoryId: String?,
    ): CatalogSyncOutcome = runCatchingSync {
        when (section) {
            CatalogSection.LIVE -> syncLiveItems(credentials, categoryId)
            CatalogSection.VOD -> syncVodItems(credentials, categoryId)
            CatalogSection.SERIES -> syncSeriesItems(credentials, categoryId)
        }
    }

    override suspend fun loadSeriesEpisodes(
        credentials: CatalogCredentials,
        seriesId: Int,
    ): CatalogSyncOutcome = runCatchingSync {
        val dao = database.seriesEpisodeDao()
        val seen = LinkedHashSet<String>()
        val batch = ArrayList<SeriesEpisodeEntity>(DEFAULT_BATCH_SIZE)
        val stats = catalogService.streamSeriesEpisodes(
            credentials.host, credentials.username, credentials.password, seriesId,
        ) { episode ->
            if (episode != null && seen.add(episode.episodeKey())) {
                batch += episode.toEntity()
            }
        }
        if (!stats.isAuthoritative) {
            return@runCatchingSync CatalogSyncOutcome.Failure("Episode data was incomplete; keeping cached episodes.")
        }
        batch.chunked(DEFAULT_BATCH_SIZE).forEach { chunk -> commit { dao.upsertAll(chunk) } }
        val stale = dao.getAllForSeries(seriesId).filterNot { it.episodeKey() in seen }
        if (stale.isNotEmpty()) {
            commit { stale.forEach { dao.deleteEpisode(it.seriesId, it.season, it.episodeNum) } }
        }
        CatalogSyncOutcome.Success(itemsUpserted = seen.size, itemsDeleted = stale.size)
    }

    private suspend fun syncLiveCategories(credentials: CatalogCredentials): CatalogSyncOutcome {
        val dao = database.liveCategoryDao()
        val seen = LinkedHashSet<String>()
        val batch = ArrayList<LiveCategoryEntity>(DEFAULT_BATCH_SIZE)
        var received = 0
        catalogService.streamLiveCategories(credentials.host, credentials.username, credentials.password) { category ->
            received++
            if (seen.add(category.categoryId)) {
                batch += LiveCategoryEntity(category.categoryId, category.categoryName, category.parentId, seen.size - 1)
                if (batch.size >= DEFAULT_BATCH_SIZE) {
                    commit { dao.upsertAll(batch.toList()) }
                    batch.clear()
                }
            }
        }
        if (batch.isNotEmpty()) commit { dao.upsertAll(batch.toList()) }
        val stale = if (received == seen.size) dao.getAllIds().filterNot { it in seen } else emptyList()
        if (stale.isNotEmpty()) commit { stale.chunked(DEFAULT_BATCH_SIZE).forEach { ids -> dao.deleteByIds(ids) } }
        return CatalogSyncOutcome.Success(categoriesUpserted = seen.size, categoriesDeleted = stale.size)
    }

    private suspend fun syncVodCategories(credentials: CatalogCredentials): CatalogSyncOutcome {
        val dao = database.vodCategoryDao()
        val seen = LinkedHashSet<String>()
        val batch = ArrayList<VodCategoryEntity>(DEFAULT_BATCH_SIZE)
        var received = 0
        catalogService.streamVodCategories(credentials.host, credentials.username, credentials.password) { category ->
            received++
            if (seen.add(category.categoryId)) {
                batch += VodCategoryEntity(category.categoryId, category.categoryName, category.parentId, seen.size - 1)
                if (batch.size >= DEFAULT_BATCH_SIZE) {
                    commit { dao.upsertAll(batch.toList()) }
                    batch.clear()
                }
            }
        }
        if (batch.isNotEmpty()) commit { dao.upsertAll(batch.toList()) }
        val stale = if (received == seen.size) dao.getAllIds().filterNot { it in seen } else emptyList()
        if (stale.isNotEmpty()) commit { stale.chunked(DEFAULT_BATCH_SIZE).forEach { ids -> dao.deleteByIds(ids) } }
        return CatalogSyncOutcome.Success(categoriesUpserted = seen.size, categoriesDeleted = stale.size)
    }

    private suspend fun syncSeriesCategories(credentials: CatalogCredentials): CatalogSyncOutcome {
        val dao = database.seriesCategoryDao()
        val seen = LinkedHashSet<String>()
        val batch = ArrayList<SeriesCategoryEntity>(DEFAULT_BATCH_SIZE)
        var received = 0
        catalogService.streamSeriesCategories(credentials.host, credentials.username, credentials.password) { category ->
            received++
            if (seen.add(category.categoryId)) {
                batch += SeriesCategoryEntity(category.categoryId, category.categoryName, category.parentId, seen.size - 1)
                if (batch.size >= DEFAULT_BATCH_SIZE) {
                    commit { dao.upsertAll(batch.toList()) }
                    batch.clear()
                }
            }
        }
        if (batch.isNotEmpty()) commit { dao.upsertAll(batch.toList()) }
        val stale = if (received == seen.size) dao.getAllIds().filterNot { it in seen } else emptyList()
        if (stale.isNotEmpty()) commit { stale.chunked(DEFAULT_BATCH_SIZE).forEach { ids -> dao.deleteByIds(ids) } }
        return CatalogSyncOutcome.Success(categoriesUpserted = seen.size, categoriesDeleted = stale.size)
    }

    private suspend fun syncLiveItems(credentials: CatalogCredentials, categoryId: String?): CatalogSyncOutcome {
        val dao = database.liveChannelDao()
        val seen = LinkedHashSet<Int>()
        val batch = ArrayList<LiveChannelEntity>(DEFAULT_BATCH_SIZE)
        val stats = catalogService.streamLiveStreams(
            credentials.host, credentials.username, credentials.password, categoryId,
        ) { channel ->
            if (channel != null && seen.add(channel.streamId)) {
                batch += channel.toEntity()
                if (batch.size >= DEFAULT_BATCH_SIZE) {
                    commit { dao.upsertAll(batch.toList()) }
                    batch.clear()
                }
            }
        }
        if (batch.isNotEmpty()) commit { dao.upsertAll(batch.toList()) }
        val stale = if (stats.invalidItems == 0) {
            (if (categoryId.isNullOrBlank()) dao.getAllIds() else dao.getIdsByCategory(categoryId)).filterNot { it in seen }
        } else emptyList()
        if (stale.isNotEmpty()) commit { stale.chunked(DEFAULT_BATCH_SIZE).forEach { ids -> dao.deleteByIds(ids) } }
        return CatalogSyncOutcome.Success(itemsUpserted = seen.size, itemsDeleted = stale.size)
    }

    private suspend fun syncVodItems(credentials: CatalogCredentials, categoryId: String?): CatalogSyncOutcome {
        val dao = database.vodItemDao()
        val seen = LinkedHashSet<Int>()
        val batch = ArrayList<VodItemEntity>(DEFAULT_BATCH_SIZE)
        val stats = catalogService.streamVodItems(
            credentials.host, credentials.username, credentials.password, categoryId,
        ) { item ->
            if (item != null && seen.add(item.streamId)) {
                batch += item.toEntity()
                if (batch.size >= DEFAULT_BATCH_SIZE) {
                    commit { dao.upsertAll(batch.toList()) }
                    batch.clear()
                }
            }
        }
        if (batch.isNotEmpty()) commit { dao.upsertAll(batch.toList()) }
        val stale = if (stats.invalidItems == 0) {
            (if (categoryId.isNullOrBlank()) dao.getAllIds() else dao.getIdsByCategory(categoryId)).filterNot { it in seen }
        } else emptyList()
        if (stale.isNotEmpty()) commit { stale.chunked(DEFAULT_BATCH_SIZE).forEach { ids -> dao.deleteByIds(ids) } }
        return CatalogSyncOutcome.Success(itemsUpserted = seen.size, itemsDeleted = stale.size)
    }

    private suspend fun syncSeriesItems(credentials: CatalogCredentials, categoryId: String?): CatalogSyncOutcome {
        val dao = database.seriesDao()
        val seen = LinkedHashSet<Int>()
        val batch = ArrayList<SeriesEntity>(DEFAULT_BATCH_SIZE)
        val stats = catalogService.streamSeriesItems(
            credentials.host, credentials.username, credentials.password, categoryId,
        ) { item ->
            if (item != null && seen.add(item.seriesId)) {
                batch += item.toEntity()
                if (batch.size >= DEFAULT_BATCH_SIZE) {
                    commit { dao.upsertAll(batch.toList()) }
                    batch.clear()
                }
            }
        }
        if (batch.isNotEmpty()) commit { dao.upsertAll(batch.toList()) }
        val stale = if (stats.invalidItems == 0) {
            (if (categoryId.isNullOrBlank()) dao.getAllIds() else dao.getIdsByCategory(categoryId)).filterNot { it in seen }
        } else emptyList()
        if (stale.isNotEmpty()) commit { stale.chunked(DEFAULT_BATCH_SIZE).forEach { ids -> dao.deleteByIds(ids) } }
        return CatalogSyncOutcome.Success(itemsUpserted = seen.size, itemsDeleted = stale.size)
    }

    private suspend fun commit(block: suspend () -> Unit) = database.withTransaction { block() }

    private suspend fun runCatchingSync(block: suspend () -> CatalogSyncOutcome): CatalogSyncOutcome = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        CatalogSyncOutcome.Failure(error.message?.takeIf { it.isNotBlank() } ?: "Catalog update failed.")
    }

    private companion object {
        const val DEFAULT_BATCH_SIZE = 250
    }
}

private fun com.streamflow.iptv.domain.model.LiveChannel.toEntity() = LiveChannelEntity(
    streamId = streamId,
    categoryId = categoryId,
    channelName = name,
    streamIcon = streamIcon,
    epgChannelId = epgChannelId,
    streamType = streamType,
    containerExtension = containerExtension,
    tvArchive = tvArchive,
    directSource = directSource,
    addedEpochSeconds = addedEpochSeconds,
    customSid = customSid,
    number = number,
)

private fun com.streamflow.iptv.domain.model.VodItem.toEntity() = VodItemEntity(
    streamId = streamId,
    categoryId = categoryId,
    name = name,
    streamIcon = streamIcon,
    rating = rating,
    containerExtension = containerExtension,
    addedEpochSeconds = addedEpochSeconds,
    youtubeTrailer = youtubeTrailer,
)

private fun com.streamflow.iptv.domain.model.SeriesItem.toEntity() = SeriesEntity(
    seriesId = seriesId,
    categoryId = categoryId,
    name = name,
    cover = cover,
    plot = plot,
    cast = cast,
    director = director,
    genre = genre,
    releaseDate = releaseDate,
    rating = rating,
    youtubeTrailer = youtubeTrailer,
    lastModifiedEpochMs = lastModifiedEpochMs,
)

private fun com.streamflow.iptv.domain.model.SeriesEpisode.toEntity() = SeriesEpisodeEntity(
    seriesId = seriesId,
    season = season,
    episodeNum = episodeNum,
    episodeId = episodeId,
    title = title,
    containerExtension = containerExtension,
    plot = plot,
    duration = duration,
    rating = rating,
)

private fun SeriesEpisodeEntity.episodeKey(): String = "$seriesId:$season:$episodeNum"

private fun com.streamflow.iptv.domain.model.SeriesEpisode.episodeKey(): String = "$seriesId:$season:$episodeNum"
