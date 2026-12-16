package com.streamflow.iptv.domain.usecase

import com.streamflow.iptv.data.remote.RemoteConfigDataSource
import com.streamflow.iptv.data.repository.LiveCatalogSyncRepository
import com.streamflow.iptv.domain.model.RemoteConfig
import com.streamflow.iptv.domain.model.SyncResult

class SyncLiveCatalogUseCase(
    private val remoteConfigDataSource: RemoteConfigDataSource,
    private val syncRepository: LiveCatalogSyncRepository,
) {

    suspend operator fun invoke(
        username: String,
        password: String,
        forceRefreshConfig: Boolean = false,
        host: String? = null,
    ): SyncResult {
        val safeUsername = username.trim()
        val safePassword = password.trim()
        if (safeUsername.isBlank() || safePassword.isBlank()) {
            return SyncResult.Failure("Username and password are required.")
        }

        val hosts = resolveHosts(host, forceRefreshConfig)
        if (hosts.isEmpty()) {
            return SyncResult.Failure(
                if (host.isNullOrBlank()) {
                    "No active IPTV host is configured."
                } else {
                    "Enter a valid server host, for example panel.example.com:8080."
                },
            )
        }

        var lastFailure: SyncResult.Failure? = null
        for (host in hosts) {
            when (val result = syncRepository.syncLiveCatalog(host, safeUsername, safePassword)) {
                is SyncResult.Success -> return result
                is SyncResult.Failure -> {
                    lastFailure = result
                    if (!isRetryableMessage(result.message)) return result
                }
            }
        }
        return lastFailure ?: SyncResult.Failure("Live catalog sync failed on all configured hosts.")
    }

    private suspend fun resolveHosts(explicitHost: String?, forceRefreshConfig: Boolean): List<String> {
        if (!explicitHost.isNullOrBlank()) {
            return listOfNotNull(RemoteConfig.normalizeHostUrl(explicitHost))
        }
        val config = runCatching {
            remoteConfigDataSource.getActiveConfig(forceRefresh = forceRefreshConfig)
        }.getOrElse {
            RemoteConfig.fallback()
        }
        return config.candidateHosts()
    }

    private fun isRetryableMessage(message: String): Boolean {
        val lower = message.lowercase()
        return lower.contains("http") ||
            lower.contains("timeout") ||
            lower.contains("network") ||
            lower.contains("unable to resolve host") ||
            lower.contains("connection") ||
            lower.contains("invalid xtream host")
    }
}
