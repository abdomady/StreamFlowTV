package com.streamflow.iptv.data.repository

import androidx.room.withTransaction
import com.streamflow.iptv.data.local.AppDatabase
import com.streamflow.iptv.data.local.entity.SeriesCategoryEntity
import com.streamflow.iptv.data.local.entity.SeriesEntity
import com.streamflow.iptv.data.local.entity.SeriesEpisodeEntity
import com.streamflow.iptv.data.remote.XtreamCatalogService
import com.streamflow.iptv.domain.model.SeriesCategory
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.domain.model.SeriesItem
import com.streamflow.iptv.domain.model.SeriesSyncReport
import com.streamflow.iptv.domain.model.SeriesSyncResult
import com.streamflow.iptv.domain.repository.SeriesCatalogSyncRepository as SeriesCatalogSyncContract
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout

class SeriesCatalogSyncRepository(
    private val database: AppDatabase,
    private val catalogService: XtreamCatalogService,
) : SeriesCatalogSyncContract {
    override
    suspend fun syncSeriesCatalog(
        host: String,
        username: String,
        password: String,
        batchSize: Int,
        seriesIdsForEpisodeSync: List<Int>,
    ): SeriesSyncResult {
        return try {
            SeriesSyncResult.Success(syncInternal(host, username, password, batchSize.coerceIn(50, 1000), seriesIdsForEpisodeSync))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            SeriesSyncResult.Failure(t.message?.takeIf { it.isNotBlank() } ?: "Series catalog sync failed.", t)
        }
    }

    private suspend fun syncInternal(
        host: String,
        username: String,
        password: String,
        batchSize: Int,
        seriesIdsForEpisodeSync: List<Int>,
    ): SeriesSyncReport {
        return database.withTransaction {
            val categoryDao = database.seriesCategoryDao()
            val seriesDao = database.seriesDao()
            val episodeDao = database.seriesEpisodeDao()
            val seenCategoryIds = LinkedHashSet<String>()
            val seenSeriesIds = LinkedHashSet<Int>()
            val categoryBatch = ArrayList<SeriesCategoryEntity>(batchSize)
            val seriesBatch = ArrayList<SeriesEntity>(batchSize)
            var categoriesUpserted = 0; var seriesUpserted = 0; var episodesUpserted = 0; var invalidItems = 0

            catalogService.streamSeriesCategories(host, username, password) { category ->
                if (seenCategoryIds.add(category.categoryId)) {
                    categoryBatch += category.toEntity(seenCategoryIds.size - 1)
                    if (categoryBatch.size >= batchSize) { categoryDao.upsertAll(categoryBatch.toList()); categoriesUpserted += categoryBatch.size; categoryBatch.clear() }
                }
            }
            if (categoryBatch.isNotEmpty()) { categoryDao.upsertAll(categoryBatch.toList()); categoriesUpserted += categoryBatch.size }
            val stats = catalogService.streamSeriesItems(host, username, password) { item ->
                if (item == null) { invalidItems++; return@streamSeriesItems }
                if (seenSeriesIds.add(item.seriesId)) {
                    seriesBatch += item.toEntity()
                    if (seriesBatch.size >= batchSize) { seriesDao.upsertAll(seriesBatch.toList()); seriesUpserted += seriesBatch.size; seriesBatch.clear() }
                }
            }
            if (seriesBatch.isNotEmpty()) { seriesDao.upsertAll(seriesBatch.toList()); seriesUpserted += seriesBatch.size }

            val seenEpisodeKeys = LinkedHashSet<String>()
            var deletedEpisodes = 0
            var episodeSeriesFailures = 0
            val episodeTargets = (seriesIdsForEpisodeSync.ifEmpty { seenSeriesIds.toList() }).filter { it in seenSeriesIds }
            for (seriesId in episodeTargets) {
                val episodeBatch = ArrayList<SeriesEpisodeEntity>(batchSize)
                val stats = try {
                    withTimeout(45_000L) {
                        catalogService.streamSeriesEpisodes(host, username, password, seriesId) { episode ->
                            if (episode == null) { invalidItems++; return@streamSeriesEpisodes }
                            val key = episode.episodeKey()
                            if (seenEpisodeKeys.add(key)) {
                                episodeBatch += episode.toEntity()
                                if (episodeBatch.size >= batchSize) {
                                    episodeDao.upsertAll(episodeBatch.toList())
                                    episodesUpserted += episodeBatch.size
                                    episodeBatch.clear()
                                }
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    episodeSeriesFailures++
                    null
                }
                if (episodeBatch.isNotEmpty()) { episodeDao.upsertAll(episodeBatch.toList()); episodesUpserted += episodeBatch.size }
                if (stats?.isAuthoritative == true) {
                    deletedEpisodes += countAndDeleteStaleEpisodes(episodeDao.getAllForSeries(seriesId), seenEpisodeKeys) { episode ->
                        episodeDao.deleteEpisode(episode.seriesId, episode.season, episode.episodeNum)
                    }
                } else if (stats != null) {
                    episodeSeriesFailures++
                }
            }

            val catalogScanReliable = invalidItems == 0 && stats.invalidItems == 0
            val staleCategoryIds = if (catalogScanReliable) categoryDao.getAllIds().filterNot { it in seenCategoryIds } else emptyList()
            val staleSeriesIds = if (catalogScanReliable) seriesDao.getAllIds().filterNot { it in seenSeriesIds } else emptyList()
            staleCategoryIds.chunked(batchSize).forEach { categoryDao.deleteByIds(it) }
            staleSeriesIds.chunked(batchSize).forEach { idChunk ->
                idChunk.forEach { seriesId ->
                    deletedEpisodes += episodeDao.countForSeries(seriesId)
                    episodeDao.deleteBySeriesId(seriesId)
                }
                seriesDao.deleteByIds(idChunk)
            }
            SeriesSyncReport(
                categoriesUpserted,
                staleCategoryIds.size,
                seriesUpserted,
                staleSeriesIds.size,
                episodesUpserted,
                deletedEpisodes,
                maxOf(invalidItems, stats.invalidItems),
                episodeSeriesFailures,
            )
        }
    }

    companion object { const val DEFAULT_BATCH_SIZE: Int = 250 }
}

private fun SeriesCategory.toEntity(sortOrder: Int) = SeriesCategoryEntity(categoryId, categoryName, parentId, sortOrder)
private fun SeriesItem.toEntity() = SeriesEntity(seriesId, categoryId, name, cover, plot, cast, director, genre, releaseDate, rating, youtubeTrailer, lastModifiedEpochMs)
private fun SeriesEpisode.toEntity() = SeriesEpisodeEntity(seriesId, season, episodeNum, episodeId, title, containerExtension, plot, duration, rating)

private fun SeriesEpisode.episodeKey(): String = "$seriesId:$season:$episodeNum"
private fun SeriesEpisodeEntity.episodeKey(): String = "$seriesId:$season:$episodeNum"

/**
 * Deletes stored episodes absent from the just-scanned key set and returns the exact number
 * removed. Kept as a small injectable helper so the count can be unit-tested without a live
 * Room database.
 */
internal suspend fun countAndDeleteStaleEpisodes(
    stored: List<SeriesEpisodeEntity>,
    seenKeys: Set<String>,
    delete: suspend (SeriesEpisodeEntity) -> Unit,
): Int {
    val stale = stored.filterNot { it.episodeKey() in seenKeys }
    for (episode in stale) delete(episode)
    return stale.size
}
