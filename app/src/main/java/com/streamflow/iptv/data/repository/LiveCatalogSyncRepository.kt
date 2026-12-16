package com.streamflow.iptv.data.repository

import androidx.room.withTransaction
import com.streamflow.iptv.data.local.AppDatabase
import com.streamflow.iptv.data.local.entity.LiveCategoryEntity
import com.streamflow.iptv.data.local.entity.LiveChannelEntity
import com.streamflow.iptv.data.remote.XtreamCatalogService
import com.streamflow.iptv.domain.model.LiveCategory
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.domain.model.SyncReport
import com.streamflow.iptv.domain.model.SyncResult
import kotlinx.coroutines.CancellationException

class LiveCatalogSyncRepository(
    private val database: AppDatabase,
    private val catalogService: XtreamCatalogService,
) {

    suspend fun syncLiveCatalog(
        host: String,
        username: String,
        password: String,
        batchSize: Int = DEFAULT_BATCH_SIZE,
    ): SyncResult {
        return try {
            val report = syncInternal(host, username, password, batchSize.coerceIn(50, 1000))
            SyncResult.Success(report)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            SyncResult.Failure(
                message = t.message?.takeIf { it.isNotBlank() } ?: "Live catalog sync failed.",
                cause = t,
            )
        }
    }

    private suspend fun syncInternal(
        host: String,
        username: String,
        password: String,
        batchSize: Int,
    ): SyncReport {
        return database.withTransaction {
            val categoryDao = database.liveCategoryDao()
            val channelDao = database.liveChannelDao()
            val seenCategoryIds = LinkedHashSet<String>()
            val seenStreamIds = LinkedHashSet<Int>()
            val categoryBatch = ArrayList<LiveCategoryEntity>(batchSize)
            val channelBatch = ArrayList<LiveChannelEntity>(batchSize)
            var categoriesUpserted = 0
            var channelsUpserted = 0
            var invalidChannels = 0

            catalogService.streamLiveCategories(host, username, password) { category ->
                if (seenCategoryIds.add(category.categoryId)) {
                    categoryBatch += category.toEntity(sortOrder = seenCategoryIds.size - 1)
                    if (categoryBatch.size >= batchSize) {
                        categoryDao.upsertAll(categoryBatch.toList())
                        categoriesUpserted += categoryBatch.size
                        categoryBatch.clear()
                    }
                }
            }
            if (categoryBatch.isNotEmpty()) {
                categoryDao.upsertAll(categoryBatch.toList())
                categoriesUpserted += categoryBatch.size
                categoryBatch.clear()
            }

            val scanStats = catalogService.streamLiveStreams(host, username, password) { channel ->
                if (channel == null) {
                    invalidChannels++
                    return@streamLiveStreams
                }
                if (seenStreamIds.add(channel.streamId)) {
                    channelBatch += channel.toEntity()
                    if (channelBatch.size >= batchSize) {
                        channelDao.upsertAll(channelBatch.toList())
                        channelsUpserted += channelBatch.size
                        channelBatch.clear()
                    }
                }
            }
            if (channelBatch.isNotEmpty()) {
                channelDao.upsertAll(channelBatch.toList())
                channelsUpserted += channelBatch.size
                channelBatch.clear()
            }

            val staleCategoryIds = categoryDao.getAllIds().filterNot { it in seenCategoryIds }
            val staleStreamIds = channelDao.getAllIds().filterNot { it in seenStreamIds }
            staleCategoryIds.chunked(batchSize).forEach { ids -> categoryDao.deleteByIds(ids) }
            staleStreamIds.chunked(batchSize).forEach { ids -> channelDao.deleteByIds(ids) }

            SyncReport(
                categoriesUpserted = categoriesUpserted,
                categoriesDeleted = staleCategoryIds.size,
                channelsUpserted = channelsUpserted,
                channelsDeleted = staleStreamIds.size,
                invalidChannelsSkipped = maxOf(invalidChannels, scanStats.invalidItems),
            )
        }
    }

    companion object {
        const val DEFAULT_BATCH_SIZE: Int = 250
    }
}

private fun LiveCategory.toEntity(sortOrder: Int): LiveCategoryEntity = LiveCategoryEntity(
    categoryId = categoryId,
    categoryName = categoryName,
    parentId = parentId,
    sortOrder = sortOrder,
)

private fun LiveChannel.toEntity(): LiveChannelEntity = LiveChannelEntity(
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
