package com.streamflow.iptv.ui.library

import com.streamflow.iptv.domain.model.ContentType
import com.streamflow.iptv.domain.model.LibraryItem
import com.streamflow.iptv.domain.model.LibraryItemKind
import com.streamflow.iptv.domain.model.LibraryKey
import com.streamflow.iptv.domain.repository.UserLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun libraryUsesStructuredKeysForEqualNumericIds() = runTest(dispatcher) {
        val live = item(ContentType.LIVE, LibraryItemKind.LIVE, 7, "Live")
        val vod = item(ContentType.VOD, LibraryItemKind.VOD, 7, "Movie")
        val seriesEpisode = item(ContentType.SERIES, LibraryItemKind.SERIES_EPISODE, 7, "Episode")
        val repo = FakeRepository(listOf(live, vod, seriesEpisode), emptyList())
        val vm = LibraryViewModel(repo)
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(3, vm.uiState.value.favorites.size)
        assertEquals(setOf(live.key, vod.key, seriesEpisode.key), vm.uiState.value.favorites.map { it.key }.toSet())
    }

    @Test
    fun favoriteAndHistoryOperationsPreserveItemMetadata() = runTest(dispatcher) {
        val episode = item(ContentType.SERIES, LibraryItemKind.SERIES_EPISODE, 42, "Episode", seriesId = 9)
        val repo = FakeRepository(emptyList(), emptyList())
        val vm = LibraryViewModel(repo) { 123L }
        vm.toggleFavorite(episode)
        repo.recordPlayback(episode, 123L)
        advanceUntilIdle()

        assertEquals(episode, repo.favorite)
        assertEquals(episode, repo.history)
    }

    @Test
    fun switchingLibrarySectionClearsPreviousSelection() = runTest(dispatcher) {
        val favorite = item(ContentType.VOD, LibraryItemKind.VOD, 7, "Movie")
        val repo = FakeRepository(listOf(favorite), emptyList())
        val vm = LibraryViewModel(repo)
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.select(favorite)
        vm.selectSection(LibrarySection.RECENT)
        advanceUntilIdle()

        assertEquals(null, vm.uiState.value.selected)
        assertEquals(LibrarySection.RECENT, vm.uiState.value.section)
    }

    @Test
    fun libraryRepositoryFailureProducesRetryableErrorState() = runTest(dispatcher) {
        val vm = LibraryViewModel(FakeRepository(emptyList(), emptyList(), failReads = true))
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(LibraryStatus.ERROR, vm.uiState.value.status)
        assertEquals(true, vm.uiState.value.errorMessage?.isNotBlank())
    }

    private fun item(
        type: ContentType,
        kind: LibraryItemKind,
        id: Int,
        title: String,
        seriesId: Int? = null,
    ) = LibraryItem(LibraryKey(type, kind, id), title, seriesId = seriesId, season = 2, episodeNum = 3)

    private class FakeRepository(
        favorites: List<LibraryItem>,
        recent: List<LibraryItem>,
        private val failReads: Boolean = false,
    ) : UserLibraryRepository {
        private val favoritesFlow = MutableStateFlow(favorites)
        private val recentFlow = MutableStateFlow(recent)
        var favorite: LibraryItem? = null
        var history: LibraryItem? = null
        override fun observeFavorites(): Flow<List<LibraryItem>> =
            if (failReads) kotlinx.coroutines.flow.flow { error("favorites unavailable") } else favoritesFlow
        override fun observeRecent(): Flow<List<LibraryItem>> =
            if (failReads) kotlinx.coroutines.flow.flow { error("history unavailable") } else recentFlow
        override suspend fun toggleFavorite(item: LibraryItem, nowEpochMs: Long) { favorite = item }
        override suspend fun removeRecent(key: LibraryKey) = Unit
        override suspend fun recordPlayback(item: LibraryItem, nowEpochMs: Long) { history = item }
    }
}
