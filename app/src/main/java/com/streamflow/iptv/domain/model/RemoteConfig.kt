package com.streamflow.iptv.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Remote host configuration fetched at startup. The remote URL that serves this payload is
 * intentionally a placeholder constant until the real endpoint is provisioned.
 */
@Serializable
data class RemoteConfig(
    @SerialName("active_host")
    val activeHost: String = DEFAULT_ACTIVE_HOST,
    @SerialName("backup_hosts")
    val backupHosts: List<String> = emptyList(),
    @SerialName("user_agent")
    val userAgent: String = DEFAULT_USER_AGENT,
) {
    fun normalized(): RemoteConfig {
        val normalizedActive = normalizeHostUrl(activeHost) ?: DEFAULT_ACTIVE_HOST
        val normalizedBackups = backupHosts
            .mapNotNull { normalizeHostUrl(it) }
            .filter { it != normalizedActive }
            .distinct()
        return copy(
            activeHost = normalizedActive,
            backupHosts = normalizedBackups,
            userAgent = userAgent.trim().ifBlank { DEFAULT_USER_AGENT },
        )
    }

    fun candidateHosts(): List<String> = buildList {
        normalizeHostUrl(activeHost)?.let { add(it) }
        backupHosts.mapNotNull { normalizeHostUrl(it) }.forEach { if (it !in this) add(it) }
        if (isEmpty()) add(DEFAULT_ACTIVE_HOST)
    }

    companion object {
        const val REMOTE_CONFIG_URL_PLACEHOLDER: String =
            "https://example.com/streamflowtv/remote-config.json"
        const val DEFAULT_ACTIVE_HOST: String = "http://example-iptv-server.local:8080"
        const val DEFAULT_USER_AGENT: String = "IPTVSmartersPro"

        fun fallback(): RemoteConfig = RemoteConfig(
            activeHost = DEFAULT_ACTIVE_HOST,
            backupHosts = emptyList(),
            userAgent = DEFAULT_USER_AGENT,
        )

        fun normalizeHostUrl(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isBlank()) return null
            val withScheme = when {
                trimmed.startsWith("http://", ignoreCase = true) -> trimmed
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                trimmed.startsWith("//") -> "http:$trimmed"
                trimmed.contains("://") -> return null
                else -> "http://$trimmed"
            }
            val withoutTrailingSlashes = withScheme.trimEnd('/')
            val schemeSeparator = "://"
            val separatorIndex = withoutTrailingSlashes.indexOf(schemeSeparator)
            if (separatorIndex <= 0) return null
            val scheme = withoutTrailingSlashes.substring(0, separatorIndex).lowercase()
            if (scheme != "http" && scheme != "https") return null
            val remainder = withoutTrailingSlashes.substring(separatorIndex + schemeSeparator.length)
            if (remainder.isBlank()) return null
            val hostPort = remainder.substringBefore('/').trim()
            if (hostPort.isBlank()) return null
            if (!isValidHostPort(hostPort)) return null
            val path = remainder.substringAfter('/', missingDelimiterValue = "")
                .trim('/')
            val normalized = if (path.isBlank()) {
                "$scheme://$hostPort"
            } else {
                "$scheme://$hostPort/$path"
            }
            return normalized
        }

        private fun isValidHostPort(hostPort: String): Boolean {
            val trimmed = hostPort.trim()
            val host: String
            val portPart: String
            if (trimmed.startsWith("[")) {
                val closing = trimmed.indexOf(']')
                if (closing <= 1) return false
                host = trimmed.substring(0, closing + 1)
                val suffix = trimmed.substring(closing + 1)
                if (suffix.isNotEmpty() && !suffix.startsWith(":")) return false
                portPart = suffix.removePrefix(":")
            } else {
                host = trimmed.substringBefore(':').trim()
                portPart = trimmed.substringAfter(':', missingDelimiterValue = "")
            }
            if (host.isBlank()) return false
            if (portPart.isNotBlank()) {
                val port = portPart.toIntOrNull() ?: return false
                if (port !in 1..65535) return false
                // Reject malformed "host:port:extra"
                if (trimmed.count { it == ':' } > 1 && !trimmed.startsWith("[")) return false
            }
            if (host.startsWith("[") && host.endsWith("]")) {
                val ipv6 = host.substring(1, host.length - 1)
                if (!ipv6.contains(':') || ipv6.any { !it.isDigit() && it.lowercaseChar() !in 'a'..'f' && it != ':' && it != '.' && it != '%' }) {
                    return false
                }
                if (trimmed.substringAfter(']', missingDelimiterValue = "").isNotEmpty() && portPart.isBlank()) return false
                return true
            }
            val hostAllowed = host.all { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }
            return hostAllowed
        }
    }
}
