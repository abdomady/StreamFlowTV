package com.streamflow.iptv.ui.catalog

import androidx.paging.PagingData
import com.streamflow.iptv.domain.model.SeriesCategory
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.domain.model.SeriesItem
import com.streamflow.iptv.domain.model.VodCategory
import com.streamflow.iptv.domain.model.VodItem
import com.streamflow.iptv.domain.repository.SeriesCatalogRepository
import com.streamflow.iptv.domain.repository.VodCatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogBrowseViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun vodSelectionAndFiltersUpdateState() = runTest(dispatcher) {
        val vm = VodBrowseViewModel(FakeVodRepository())
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onCategorySelected("movies")
        vm.onQueryChange("matrix")
        vm.onSelected(CatalogCard(7, "The Matrix", "Movie", "mp4"))
        advanceUntilIdle()

        assertEquals(CatalogStatus.READY, vm.uiState.value.status)
        assertEquals("movies", vm.uiState.value.selectedCategoryId)
        assertEquals("matrix", vm.uiState.value.query)
        assertEquals(7, vm.uiState.value.selected?.id)
    }

    @Test
    fun seriesSelectionLoadsEpisodesInsteadOfDirectPlayState() = runTest(dispatcher) {
        val vm = SeriesBrowseViewModel(FakeSeriesRepository())
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onSelected(CatalogCard(9, "Example Series", "Series", null))
        advanceUntilIdle()

        assertEquals(CatalogStatus.READY, vm.uiState.value.status)
        assertNotNull(vm.uiState.value.selected)
        assertEquals(2, vm.uiState.value.episodes.size)
        assertEquals(setOf(2, 3), vm.uiState.value.episodes.map { it.episodeNum }.toSet())
    }

    @Test
    fun seriesSeasonSelectionFiltersVisibleEpisodes() = runTest(dispatcher) {
        val vm = SeriesBrowseViewModel(FakeSeriesRepository())
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onSelected(CatalogCard(9, "Example Series", "Series", null))
        advanceUntilIdle()
        vm.onSeasonSelected(2)
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.selectedSeason)
        assertEquals(listOf(3), vm.uiState.value.visibleEpisodes.map { it.episodeNum })
    }

    @Test
    fun categoryFailureProducesRetryableErrorState() = runTest(dispatcher) {
        val vm = VodBrowseViewModel(FakeVodRepository(categoryFailure = true))
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(CatalogStatus.ERROR, vm.uiState.value.status)
        assertNotNull(vm.uiState.value.errorMessage)
    }

    private class FakeVodRepository(private val categoryFailure: Boolean = false) : VodCatalogRepository {
        override fun observeCategories(): Flow<List<VodCategory>> =
            if (categoryFailure) flow { error("category unavailable") } else MutableStateFlow(listOf(VodCategory("movies", "Movies")))

        override fun pagingItems(categoryId: String?, query: String): Flow<PagingData<VodItem>> =
            MutableStateFlow(PagingData.empty())
    }

    private class FakeSeriesRepository : SeriesCatalogRepository {
        override fun observeCategories(): Flow<List<SeriesCategory>> =
            MutableStateFlow(listOf(SeriesCategory("drama", "Drama")))

        override fun pagingSeries(categoryId: String?, query: String): Flow<PagingData<SeriesItem>> =
            MutableStateFlow(PagingData.empty())

        override fun episodesForSeries(seriesId: Int): Flow<List<SeriesEpisode>> =
            MutableStateFlow(
                listOf(
                    SeriesEpisode(seriesId, 101, 1, 2, "Episode Two"),
                    SeriesEpisode(seriesId, 102, 2, 3, "Episode Three"),
                ),
            )
    }
}
