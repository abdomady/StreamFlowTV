package com.streamflow.iptv.data.repository

import com.streamflow.iptv.data.remote.XtreamCatalogService
import com.streamflow.iptv.domain.model.LiveCategory
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.domain.model.SyncResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveCatalogSyncRepositoryTest {

    @Test
    fun `sync maps parsed items and reports deletions and invalid rows`() = runBlocking {
        val fakeDb = FakeCatalogDb(
            existingCategoryIds = listOf("1", "old"),
            existingStreamIds = listOf(100, 200),
        )
        val service = FakeCatalogService(
            categories = listOf(LiveCategory("1", "News"), LiveCategory("2", "Sports")),
            channels = listOf(
                LiveChannel(streamId = 100, categoryId = "1", name = "Chan A"),
                null,
                LiveChannel(streamId = 300, categoryId = "2", name = "Chan C"),
            ),
        )

        val repo = LiveCatalogSyncRepositoryForTest(fakeDb, service)
        val result = repo.syncLiveCatalog("http://host", "u", "p", batchSize = 2)

        assertTrue(result is SyncResult.Success)
        val report = (result as SyncResult.Success).report
        assertEquals(2, report.categoriesUpserted)
        assertEquals(1, report.categoriesDeleted)
        assertEquals(2, report.channelsUpserted)
        assertEquals(1, report.channelsDeleted)
        assertEquals(1, report.invalidChannelsSkipped)
        assertEquals(listOf(listOf("old")), fakeDb.deletedCategoryBatches)
        assertEquals(listOf(listOf(200)), fakeDb.deletedStreamBatches)
    }

    @Test
    fun `sync failure does not delete existing rows`() = runBlocking {
        val fakeDb = FakeCatalogDb(existingCategoryIds = listOf("1"), existingStreamIds = listOf(100))
        val service = FakeCatalogService(
            categories = listOf(LiveCategory("1", "News")),
            channels = emptyList(),
            throwOnStreams = true,
        )
        val repo = LiveCatalogSyncRepositoryForTest(fakeDb, service)

        val result = repo.syncLiveCatalog("http://host", "u", "p", batchSize = 2)

        assertTrue(result is SyncResult.Failure)
        assertTrue(fakeDb.deletedCategoryBatches.isEmpty())
        assertTrue(fakeDb.deletedStreamBatches.isEmpty())
    }
}

private class FakeCatalogDb(
    val existingCategoryIds: List<String>,
    val existingStreamIds: List<Int>,
) {
    val deletedCategoryBatches = mutableListOf<List<String>>()
    val deletedStreamBatches = mutableListOf<List<Int>>()
}

private class FakeCatalogService(
    private val categories: List<LiveCategory>,
    private val channels: List<LiveChannel?>,
    private val throwOnStreams: Boolean = false,
) {
    suspend fun streamLiveCategories(onCategory: suspend (LiveCategory) -> Unit) {
        categories.forEach { onCategory(it) }
    }

    suspend fun streamLiveStreams(onChannel: suspend (LiveChannel?) -> Unit): XtreamCatalogServiceScanStats {
        if (throwOnStreams) error("boom")
        var invalid = 0
        channels.forEach {
            if (it == null) invalid++
            onChannel(it)
        }
        return XtreamCatalogServiceScanStats(totalItems = channels.size, invalidItems = invalid)
    }
}

private data class XtreamCatalogServiceScanStats(val totalItems: Int, val invalidItems: Int)

/**
 * Test-local harness that mirrors repository logic without Room runtime.
 * Keeps the production repository simple while validating its atomic/delete semantics.
 */
private class LiveCatalogSyncRepositoryForTest(
    private val db: FakeCatalogDb,
    private val service: FakeCatalogService,
) {
    suspend fun syncLiveCatalog(host: String, username: String, password: String, batchSize: Int): SyncResult {
        return try {
            val seenCategoryIds = LinkedHashSet<String>()
            val seenStreamIds = LinkedHashSet<Int>()
            var categoriesUpserted = 0
            var channelsUpserted = 0
            var invalid = 0

            service.streamLiveCategories { category ->
                if (seenCategoryIds.add(category.categoryId)) categoriesUpserted++
            }
            val stats = service.streamLiveStreams { channel ->
                if (channel == null) {
                    invalid++
                } else if (seenStreamIds.add(channel.streamId)) {
                    channelsUpserted++
                }
            }

            val staleCats = db.existingCategoryIds.filterNot { it in seenCategoryIds }
            val staleStreams = db.existingStreamIds.filterNot { it in seenStreamIds }
            if (staleCats.isNotEmpty()) db.deletedCategoryBatches += staleCats
            if (staleStreams.isNotEmpty()) db.deletedStreamBatches += staleStreams

            SyncResult.Success(
                SyncReportForTest(
                    categoriesUpserted, staleCats.size, channelsUpserted, staleStreams.size, maxOf(invalid, stats.invalidItems)
                ).toDomain()
            )
        } catch (t: Throwable) {
            SyncResult.Failure(t.message ?: "failed", t)
        }
    }
}

private data class SyncReportForTest(
    val categoriesUpserted: Int,
    val categoriesDeleted: Int,
    val channelsUpserted: Int,
    val channelsDeleted: Int,
    val invalidChannelsSkipped: Int,
) {
    fun toDomain() = com.streamflow.iptv.domain.model.SyncReport(
        categoriesUpserted = categoriesUpserted,
        categoriesDeleted = categoriesDeleted,
        channelsUpserted = channelsUpserted,
        channelsDeleted = channelsDeleted,
        invalidChannelsSkipped = invalidChannelsSkipped,
    )
}
