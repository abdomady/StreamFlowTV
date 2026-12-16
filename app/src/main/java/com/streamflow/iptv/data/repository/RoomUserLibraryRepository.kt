package com.streamflow.iptv.data.repository

import com.streamflow.iptv.data.local.AppDatabase
import com.streamflow.iptv.data.local.entity.FavoriteChannelEntity
import com.streamflow.iptv.data.local.entity.WatchHistoryEntity
import com.streamflow.iptv.domain.model.ContentType
import com.streamflow.iptv.domain.model.LibraryItem
import com.streamflow.iptv.domain.model.LibraryItemKind
import com.streamflow.iptv.domain.model.LibraryKey
import com.streamflow.iptv.domain.repository.UserLibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomUserLibraryRepository(
    database: AppDatabase,
) : UserLibraryRepository {
    private val favoriteDao = database.favoriteChannelDao()
    private val historyDao = database.watchHistoryDao()

    override fun observeFavorites(): Flow<List<LibraryItem>> =
        favoriteDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observeRecent(): Flow<List<LibraryItem>> =
        historyDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun toggleFavorite(item: LibraryItem, nowEpochMs: Long) {
        favoriteDao.toggleFavorite(
            streamId = item.key.streamId,
            nowEpochMs = nowEpochMs,
            contentType = item.key.contentType.storageKey,
            itemKind = item.key.itemKind.storageKey,
            title = item.title,
            imageUrl = item.imageUrl,
            categoryId = item.categoryId,
            containerExtension = item.containerExtension,
            seriesId = item.seriesId,
            season = item.season,
            episodeNum = item.episodeNum,
        )
    }

    override suspend fun removeRecent(key: LibraryKey) {
        historyDao.deleteByKey(key.streamId, key.contentType.storageKey, key.itemKind.storageKey)
    }

    override suspend fun recordPlayback(item: LibraryItem, nowEpochMs: Long) {
        historyDao.upsert(
            WatchHistoryEntity(
                contentType = item.key.contentType.storageKey,
                itemKind = item.key.itemKind.storageKey,
                streamId = item.key.streamId,
                title = item.title,
                imageUrl = item.imageUrl,
                categoryId = item.categoryId,
                containerExtension = item.containerExtension,
                seriesId = item.seriesId,
                season = item.season,
                episodeNum = item.episodeNum,
                lastWatchedEpochMs = nowEpochMs,
                lastPositionMs = item.lastPositionMs,
                durationMs = item.durationMs,
            ),
        )
    }
}

private fun FavoriteChannelEntity.toDomain() = LibraryItem(
    key = LibraryKey(ContentType.fromStorageKey(contentType), LibraryItemKind.fromStorageKey(itemKind), streamId),
    title = title,
    imageUrl = imageUrl,
    categoryId = categoryId,
    containerExtension = containerExtension,
    seriesId = seriesId,
    season = season,
    episodeNum = episodeNum,
)

private fun WatchHistoryEntity.toDomain() = LibraryItem(
    key = LibraryKey(ContentType.fromStorageKey(contentType), LibraryItemKind.fromStorageKey(itemKind), streamId),
    title = title,
    imageUrl = imageUrl,
    categoryId = categoryId,
    containerExtension = containerExtension,
    seriesId = seriesId,
    season = season,
    episodeNum = episodeNum,
    lastPositionMs = lastPositionMs,
    durationMs = durationMs,
)

