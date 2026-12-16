package com.streamflow.iptv.domain.repository

import com.streamflow.iptv.domain.model.LibraryItem
import com.streamflow.iptv.domain.model.LibraryKey
import kotlinx.coroutines.flow.Flow

interface UserLibraryRepository {
    fun observeFavorites(): Flow<List<LibraryItem>>
    fun observeRecent(): Flow<List<LibraryItem>>
    suspend fun toggleFavorite(item: LibraryItem, nowEpochMs: Long)
    suspend fun removeRecent(key: LibraryKey)
    suspend fun recordPlayback(item: LibraryItem, nowEpochMs: Long)
}
