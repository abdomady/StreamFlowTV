package com.streamflow.iptv.domain.usecase

import com.streamflow.iptv.domain.model.RemoteConfig
import com.streamflow.iptv.domain.model.VodSyncResult
import com.streamflow.iptv.domain.repository.RemoteConfigDataSource
import com.streamflow.iptv.domain.repository.VodCatalogSyncRepository

class SyncVodCatalogUseCase(
    private val remoteConfigDataSource: RemoteConfigDataSource,
    private val syncCatalog: suspend (host: String, username: String, password: String) -> VodSyncResult,
) {
    constructor(
        remoteConfigDataSource: RemoteConfigDataSource,
        syncRepository: VodCatalogSyncRepository,
    ) : this(
        remoteConfigDataSource = remoteConfigDataSource,
        syncCatalog = { host, username, password -> syncRepository.syncVodCatalog(host, username, password) },
    )
    suspend operator fun invoke(
        username: String,
        password: String,
        forceRefreshConfig: Boolean = false,
        host: String? = null,
    ): VodSyncResult {
        val safeUsername = username.trim()
        val safePassword = password.trim()
        if (safeUsername.isBlank() || safePassword.isBlank()) {
            return VodSyncResult.Failure("Username and password are required.")
        }
        val hosts = resolveHosts(host, forceRefreshConfig)
        if (hosts.isEmpty()) {
            return VodSyncResult.Failure(
                if (host.isNullOrBlank()) "No active IPTV host is configured."
                else "Enter a valid server host, for example panel.example.com:8080.",
            )
        }
        var lastFailure: VodSyncResult.Failure? = null
        for (candidate in hosts) {
            when (val result = syncCatalog(candidate, safeUsername, safePassword)) {
                is VodSyncResult.Success -> return result
                is VodSyncResult.Failure -> {
                    lastFailure = result
                    if (!isRetryableMessage(result.message)) return result
                }
            }
        }
        return lastFailure ?: VodSyncResult.Failure("VOD catalog sync failed on all configured hosts.")
    }

    private suspend fun resolveHosts(explicitHost: String?, forceRefreshConfig: Boolean): List<String> {
        if (!explicitHost.isNullOrBlank()) return listOfNotNull(RemoteConfig.normalizeHostUrl(explicitHost))
        val config = runCatching { remoteConfigDataSource.getActiveConfig(forceRefreshConfig) }
            .getOrElse { RemoteConfig.fallback() }
        return config.candidateHosts()
    }

    private fun isRetryableMessage(message: String): Boolean {
        val lower = message.lowercase()
        return lower.contains("http") || lower.contains("timeout") || lower.contains("network") ||
            lower.contains("unable to resolve host") || lower.contains("connection") ||
            lower.contains("invalid xtream host")
    }
}
