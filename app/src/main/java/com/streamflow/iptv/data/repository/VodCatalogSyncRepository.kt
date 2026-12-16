package com.streamflow.iptv.data.repository

import androidx.room.withTransaction
import com.streamflow.iptv.data.local.AppDatabase
import com.streamflow.iptv.data.local.entity.VodCategoryEntity
import com.streamflow.iptv.data.local.entity.VodItemEntity
import com.streamflow.iptv.data.remote.XtreamCatalogService
import com.streamflow.iptv.domain.model.VodCategory
import com.streamflow.iptv.domain.model.VodItem
import com.streamflow.iptv.domain.model.VodSyncReport
import com.streamflow.iptv.domain.model.VodSyncResult
import com.streamflow.iptv.domain.repository.VodCatalogSyncRepository as VodCatalogSyncContract
import kotlinx.coroutines.CancellationException

class VodCatalogSyncRepository(
    private val database: AppDatabase,
    private val catalogService: XtreamCatalogService,
) : VodCatalogSyncContract {
    override
    suspend fun syncVodCatalog(host: String, username: String, password: String, batchSize: Int): VodSyncResult {
        return try {
            VodSyncResult.Success(syncInternal(host, username, password, batchSize.coerceIn(50, 1000)))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            VodSyncResult.Failure(t.message?.takeIf { it.isNotBlank() } ?: "VOD catalog sync failed.", t)
        }
    }

    private suspend fun syncInternal(host: String, username: String, password: String, batchSize: Int): VodSyncReport {
        return database.withTransaction {
            val categoryDao = database.vodCategoryDao()
            val itemDao = database.vodItemDao()
            val seenCategoryIds = LinkedHashSet<String>()
            val seenItemIds = LinkedHashSet<Int>()
            val categoryBatch = ArrayList<VodCategoryEntity>(batchSize)
            val itemBatch = ArrayList<VodItemEntity>(batchSize)
            var categoriesUpserted = 0; var itemsUpserted = 0; var invalidItems = 0

            catalogService.streamVodCategories(host, username, password) { category ->
                if (seenCategoryIds.add(category.categoryId)) {
                    categoryBatch += category.toEntity(seenCategoryIds.size - 1)
                    if (categoryBatch.size >= batchSize) { categoryDao.upsertAll(categoryBatch.toList()); categoriesUpserted += categoryBatch.size; categoryBatch.clear() }
                }
            }
            if (categoryBatch.isNotEmpty()) { categoryDao.upsertAll(categoryBatch.toList()); categoriesUpserted += categoryBatch.size }
            val stats = catalogService.streamVodItems(host, username, password) { item ->
                if (item == null) { invalidItems++; return@streamVodItems }
                if (seenItemIds.add(item.streamId)) {
                    itemBatch += item.toEntity()
                    if (itemBatch.size >= batchSize) { itemDao.upsertAll(itemBatch.toList()); itemsUpserted += itemBatch.size; itemBatch.clear() }
                }
            }
            if (itemBatch.isNotEmpty()) { itemDao.upsertAll(itemBatch.toList()); itemsUpserted += itemBatch.size }
            val scanReliable = invalidItems == 0 && stats.invalidItems == 0
            val staleCategoryIds = if (scanReliable) categoryDao.getAllIds().filterNot { it in seenCategoryIds } else emptyList()
            val staleItemIds = if (scanReliable) itemDao.getAllIds().filterNot { it in seenItemIds } else emptyList()
            staleCategoryIds.chunked(batchSize).forEach { categoryDao.deleteByIds(it) }
            staleItemIds.chunked(batchSize).forEach { itemDao.deleteByIds(it) }
            VodSyncReport(categoriesUpserted, staleCategoryIds.size, itemsUpserted, staleItemIds.size, maxOf(invalidItems, stats.invalidItems))
        }
    }

    companion object { const val DEFAULT_BATCH_SIZE: Int = 250 }
}

private fun VodCategory.toEntity(sortOrder: Int) = VodCategoryEntity(categoryId, categoryName, parentId, sortOrder)
private fun VodItem.toEntity() = VodItemEntity(streamId, categoryId, name, streamIcon, rating, containerExtension, addedEpochSeconds, youtubeTrailer)
