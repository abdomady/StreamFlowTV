package com.streamflow.iptv.data.repository

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.streamflow.iptv.data.local.AppDatabase
import com.streamflow.iptv.domain.service.PlaybackActivitySignal
import com.streamflow.iptv.data.remote.NetworkClientProvider
import com.streamflow.iptv.data.remote.RemoteConfigRepository
import com.streamflow.iptv.data.remote.XtreamCatalogService
import com.streamflow.iptv.domain.model.SyncResult
import com.streamflow.iptv.domain.usecase.SyncLiveCatalogUseCase

/**
 * Background sync skeleton. It defers heavy sync when playback is active to avoid contention.
 * Credential/config inputs are intentionally minimal for now and will be wired by settings/session.
 */
class LiveCatalogSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (inputData.getBoolean(KEY_PLAYER_ACTIVE, false) || PlaybackActivitySignal.isPlaybackActive()) {
            Log.i(TAG, "Playback active; deferring live catalog sync")
            return Result.retry()
        }

        val username = inputData.getString(KEY_USERNAME)?.trim().orEmpty()
        val password = inputData.getString(KEY_PASSWORD)?.trim().orEmpty()
        if (username.isBlank() || password.isBlank()) {
            Log.i(TAG, "Missing credentials; skipping live catalog sync")
            return Result.success()
        }

        val okHttpClient = NetworkClientProvider.provideOkHttpClient()
        val json = NetworkClientProvider.provideLenientJson()
        val configRepo = RemoteConfigRepository(
            context = applicationContext,
            okHttpClient = okHttpClient,
            json = json,
        )
        val database = AppDatabase.getInstance(applicationContext)
        val catalogService = XtreamCatalogService(okHttpClient = okHttpClient, json = json)
        val syncRepository = LiveCatalogSyncRepository(database = database, catalogService = catalogService)
        val useCase = SyncLiveCatalogUseCase(configRepo, syncRepository)

        return when (val result = useCase(username = username, password = password)) {
            is SyncResult.Success -> {
                Log.i(TAG, "Sync complete: ${result.report}")
                Result.success()
            }
            is SyncResult.Failure -> {
                Log.w(TAG, "Sync failed: ${result.message}")
                if (isRetryable(result.message)) Result.retry() else Result.failure()
            }
        }
    }

    private fun isRetryable(message: String): Boolean {
        val lower = message.lowercase()
        return lower.contains("http") ||
            lower.contains("timeout") ||
            lower.contains("network") ||
            lower.contains("unable to resolve host") ||
            lower.contains("connection")
    }

    companion object {
        const val KEY_USERNAME: String = "username"
        const val KEY_PASSWORD: String = "password"
        const val KEY_PLAYER_ACTIVE: String = "player_active"
        private const val TAG: String = "LiveCatalogSyncWorker"
    }
}
