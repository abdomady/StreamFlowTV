package com.streamflow.iptv.domain.usecase

import com.streamflow.iptv.data.remote.RemoteConfigDataSource
import com.streamflow.iptv.domain.model.RemoteConfig
import com.streamflow.iptv.domain.model.SeriesSyncReport
import com.streamflow.iptv.domain.model.SeriesSyncResult
import com.streamflow.iptv.domain.model.VodSyncReport
import com.streamflow.iptv.domain.model.VodSyncResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncVodSeriesCatalogUseCaseTest {
    @Test
    fun vodSync_rejectsMissingCredentials() = runBlocking {
        val useCase = SyncVodCatalogUseCase(fakeRemoteConfig(), syncCatalog = { _, _, _ -> error("must not sync") })
        val result = useCase("", "p")
        assertTrue(result is VodSyncResult.Failure)
    }

    @Test
    fun vodSync_usesExplicitHostAndFallsBackOnRetryableFailure() = runBlocking {
        val hosts = mutableListOf<String>()
        val useCase = SyncVodCatalogUseCase(
            fakeRemoteConfig(),
            syncCatalog = { host, _, _ ->
                hosts += host
                if (host.contains("bad")) VodSyncResult.Failure("network timeout")
                else VodSyncResult.Success(VodSyncReport(1, 0, 2, 0, 0))
            },
        )
        val result = useCase("u", "p", host = "bad.example.com:8080")
        // explicit host means one candidate; retryable failure is returned (no remote-config fallback)
        assertTrue(result is VodSyncResult.Failure)
        assertEquals(listOf("http://bad.example.com:8080"), hosts)
    }

    @Test
    fun seriesSync_usesRemoteConfigCandidatesAndPassesEpisodeIds() = runBlocking {
        val seen = mutableListOf<Pair<String, List<Int>>>()
        val useCase = SyncSeriesCatalogUseCase(
            fakeRemoteConfig(listOf("http://a.example", "http://b.example")),
            syncCatalog = { host, _, _, ids ->
                seen += host to ids
                if (host.contains("a.example")) SeriesSyncResult.Failure("HTTP 500")
                else SeriesSyncResult.Success(SeriesSyncReport(1, 0, 1, 0, 3, 0, 0))
            },
        )
        val result = useCase("u", "p", seriesIdsForEpisodeSync = listOf(7, 8))
        assertTrue(result is SeriesSyncResult.Success)
        assertEquals(listOf("http://a.example", "http://b.example"), seen.map { it.first })
        assertEquals(listOf(7, 8), seen.first().second)
    }

    private fun fakeRemoteConfig(hosts: List<String> = emptyList()): RemoteConfigDataSource =
        object : RemoteConfigDataSource {
            override suspend fun getActiveConfig(forceRefresh: Boolean): RemoteConfig =
                RemoteConfig(activeHost = hosts.firstOrNull().orEmpty(), backupHosts = hosts.drop(1))
        }
}
