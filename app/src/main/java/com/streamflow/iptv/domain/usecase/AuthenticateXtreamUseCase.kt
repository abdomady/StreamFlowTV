package com.streamflow.iptv.domain.usecase

import com.streamflow.iptv.data.remote.RemoteConfigDataSource
import com.streamflow.iptv.data.remote.XtreamAuthService
import com.streamflow.iptv.domain.model.RemoteConfig
import com.streamflow.iptv.domain.model.XtreamAuthError
import com.streamflow.iptv.domain.model.XtreamAuthResult

class AuthenticateXtreamUseCase(
    private val remoteConfigDataSource: RemoteConfigDataSource,
    private val xtreamAuthService: XtreamAuthService,
) {

    suspend operator fun invoke(
        username: String,
        password: String,
        forceRefreshConfig: Boolean = false,
        host: String? = null,
    ): XtreamAuthResult {
        val hosts = resolveHosts(host, forceRefreshConfig)
        if (hosts.isEmpty()) {
            val message = if (host.isNullOrBlank()) {
                "No active IPTV host is configured."
            } else {
                "Enter a valid server host, for example panel.example.com:8080."
            }
            return XtreamAuthResult.Failure(
                error = XtreamAuthError.CONFIG_MISSING,
                message = message,
            )
        }

        var lastFailure: XtreamAuthResult.Failure? = null
        for (host in hosts) {
            val result = xtreamAuthService.authenticate(
                host = host,
                username = username,
                password = password,
            )
            when (result) {
                is XtreamAuthResult.Authenticated -> return result
                is XtreamAuthResult.Failure -> {
                    lastFailure = result
                    val shouldTryNextHost = shouldFallbackToNextHost(result.error)
                    if (!shouldTryNextHost) return result
                }
            }
        }

        return lastFailure ?: XtreamAuthResult.Failure(
            error = XtreamAuthError.CONFIG_MISSING,
            message = "No reachable IPTV host was found.",
        )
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

    private fun shouldFallbackToNextHost(error: XtreamAuthError): Boolean {
        return error == XtreamAuthError.NETWORK ||
            error == XtreamAuthError.SERVER_ERROR ||
            error == XtreamAuthError.INVALID_RESPONSE ||
            error == XtreamAuthError.CONFIG_MISSING
    }
}
