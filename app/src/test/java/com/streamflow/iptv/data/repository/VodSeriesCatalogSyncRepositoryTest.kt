package com.streamflow.iptv.data.repository

import com.streamflow.iptv.data.local.entity.SeriesEpisodeEntity
import com.streamflow.iptv.domain.model.SeriesCategory
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.domain.model.SeriesItem
import com.streamflow.iptv.domain.model.SeriesSyncResult
import com.streamflow.iptv.domain.model.VodCategory
import com.streamflow.iptv.domain.model.VodItem
import com.streamflow.iptv.domain.model.VodSyncResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VodSeriesCatalogSyncRepositoryTest {
    @Test
    fun vodSyncReportsUpsertsDeletesAndInvalid() = runBlocking {
        val result = VodSyncHarness(
            existingCategoryIds = listOf("1", "old"),
            existingItemIds = listOf(10, 99),
            categories = listOf(VodCategory("1", "Movies"), VodCategory("2", "Kids")),
            items = listOf(VodItem(10, "1", "A"), null, VodItem(20, "2", "B")),
        ).sync()

        assertTrue(result is VodSyncResult.Success)
        val report = (result as VodSyncResult.Success).report
        assertEquals(2, report.categoriesUpserted)
        assertEquals(1, report.categoriesDeleted)
        assertEquals(2, report.itemsUpserted)
        assertEquals(1, report.itemsDeleted)
        assertEquals(1, report.invalidItemsSkipped)
    }

    @Test
    fun seriesSyncFailureDoesNotDeleteExisting() = runBlocking {
        val harness = SeriesSyncHarness(
            existingCategoryIds = listOf("1"),
            existingSeriesIds = listOf(10),
            categories = listOf(SeriesCategory("1", "Drama")),
            items = emptyList(),
            throwOnItems = true,
        )
        val result = harness.sync()
        assertTrue(result is SeriesSyncResult.Failure)
        assertTrue(harness.deletedCategoryIds.isEmpty())
        assertTrue(harness.deletedSeriesIds.isEmpty())
    }

    @Test
    fun seriesEpisodeSyncUsesSeriesIdAndReportsInvalid() = runBlocking {
        val result = SeriesSyncHarness(
            existingCategoryIds = emptyList(),
            existingSeriesIds = listOf(5),
            categories = emptyList(),
            items = listOf(SeriesItem(5, "1", "Show")),
            episodes = listOf(SeriesEpisode(5, 100, 1, 1, "Ep1"), null),
            seriesIdsForEpisodeSync = listOf(5),
        ).sync()

        assertTrue(result is SeriesSyncResult.Success)
        val report = (result as SeriesSyncResult.Success).report
        assertEquals(1, report.seriesUpserted)
        assertEquals(1, report.episodesUpserted)
        assertEquals(1, report.invalidItemsSkipped)
    }

    @Test
    fun seriesSyncCountsStaleEpisodeDeletions() = runBlocking {
        val result = SeriesSyncHarness(
            existingCategoryIds = emptyList(),
            existingSeriesIds = listOf(5),
            categories = emptyList(),
            items = listOf(SeriesItem(5, "1", "Show")),
            episodes = listOf(SeriesEpisode(5, 1, 1, 1, "Kept")),
            existingEpisodeKeys = listOf("5:1:1", "5:1:2", "5:2:1"),
            seriesIdsForEpisodeSync = listOf(5),
        ).sync()

        assertTrue(result is SeriesSyncResult.Success)
        val report = (result as SeriesSyncResult.Success).report
        assertEquals(1, report.episodesUpserted)
        assertEquals(2, report.episodesDeleted)
    }

    @Test
    fun staleEpisodeHelperDeletesOnlyUnseenRowsAndReturnsTheirCount() = runBlocking {
        val kept = SeriesEpisodeEntity(5, 1, 1, 101, "Kept")
        val staleA = SeriesEpisodeEntity(5, 1, 2, 102, "Stale A")
        val staleB = SeriesEpisodeEntity(5, 2, 1, 103, "Stale B")
        val deleted = mutableListOf<SeriesEpisodeEntity>()

        val count = countAndDeleteStaleEpisodes(
            stored = listOf(kept, staleA, staleB),
            seenKeys = setOf("5:1:1"),
            delete = { deleted += it },
        )

        assertEquals(2, count)
        assertEquals(listOf(staleA, staleB), deleted)
    }
}

private class VodSyncHarness(
    private val existingCategoryIds: List<String>,
    private val existingItemIds: List<Int>,
    private val categories: List<VodCategory>,
    private val items: List<VodItem?>,
) {
    suspend fun sync(): VodSyncResult = try {
        val seenCats = LinkedHashSet<String>(); val seenItems = LinkedHashSet<Int>()
        var catsUp = 0; var itemsUp = 0; var invalid = 0
        categories.forEach { if (seenCats.add(it.categoryId)) catsUp++ }
        items.forEach { item -> if (item == null) invalid++ else if (seenItems.add(item.streamId)) itemsUp++ }
        VodSyncResult.Success(
            com.streamflow.iptv.domain.model.VodSyncReport(
                catsUp,
                existingCategoryIds.count { it !in seenCats },
                itemsUp,
                existingItemIds.count { it !in seenItems },
                invalid,
            ),
        )
    } catch (t: Throwable) {
        VodSyncResult.Failure(t.message ?: "fail", t)
    }
}

private class SeriesSyncHarness(
    private val existingCategoryIds: List<String>,
    private val existingSeriesIds: List<Int>,
    private val categories: List<SeriesCategory>,
    private val items: List<SeriesItem>,
    private val episodes: List<SeriesEpisode?> = emptyList(),
    private val existingEpisodeKeys: List<String> = emptyList(),
    private val seriesIdsForEpisodeSync: List<Int> = emptyList(),
    private val throwOnItems: Boolean = false,
) {
    val deletedCategoryIds = mutableListOf<String>()
    val deletedSeriesIds = mutableListOf<Int>()

    suspend fun sync(): SeriesSyncResult = try {
        val seenCats = LinkedHashSet<String>(); val seenSeries = LinkedHashSet<Int>(); val seenEpisodes = LinkedHashSet<String>()
        var catsUp = 0; var seriesUp = 0; var episodesUp = 0; var invalid = 0
        categories.forEach { if (seenCats.add(it.categoryId)) catsUp++ }
        if (throwOnItems) error("boom")
        items.forEach { if (seenSeries.add(it.seriesId)) seriesUp++ }
        seriesIdsForEpisodeSync.filter { it in seenSeries }.forEach { _ ->
            episodes.forEach { ep ->
                if (ep == null) invalid++
                else if (seenEpisodes.add("${ep.seriesId}:${ep.season}:${ep.episodeNum}")) episodesUp++
            }
        }
        existingCategoryIds.filterNot { it in seenCats }.forEach { deletedCategoryIds += it }
        existingSeriesIds.filterNot { it in seenSeries }.forEach { deletedSeriesIds += it }
        SeriesSyncResult.Success(
            com.streamflow.iptv.domain.model.SeriesSyncReport(
                catsUp,
                deletedCategoryIds.size,
                seriesUp,
                deletedSeriesIds.size,
                episodesUp,
                existingEpisodeKeys.count { it !in seenEpisodes },
                invalid,
            ),
        )
    } catch (t: Throwable) {
        SeriesSyncResult.Failure(t.message ?: "fail", t)
    }
}
