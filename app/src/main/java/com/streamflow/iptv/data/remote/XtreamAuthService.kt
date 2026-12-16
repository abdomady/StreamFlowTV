package com.streamflow.iptv.data.remote

import com.streamflow.iptv.domain.model.RemoteConfig
import com.streamflow.iptv.domain.model.XtreamAccountInfo
import com.streamflow.iptv.domain.model.XtreamAuthApiResponse
import com.streamflow.iptv.domain.model.XtreamAuthError
import com.streamflow.iptv.domain.model.XtreamAuthResult
import com.streamflow.iptv.domain.model.XtreamAuthStatus
import com.streamflow.iptv.domain.model.XtreamServerInfoDto
import com.streamflow.iptv.domain.model.XtreamUserInfoDto
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

class XtreamAuthService(
    private val okHttpClient: OkHttpClient = NetworkClientProvider.provideOkHttpClient(),
    private val json: Json = NetworkClientProvider.provideLenientJson(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun authenticate(
        host: String,
        username: String,
        password: String,
    ): XtreamAuthResult = withContext(ioDispatcher) {
        val normalizedHost = RemoteConfig.normalizeHostUrl(host)
            ?: return@withContext XtreamAuthResult.Failure(
                error = XtreamAuthError.CONFIG_MISSING,
                message = "Active host is missing or invalid.",
            )
        val safeUsername = username.trim()
        val safePassword = password.trim()
        if (safeUsername.isBlank() || safePassword.isBlank()) {
            return@withContext XtreamAuthResult.Failure(
                error = XtreamAuthError.INVALID_CREDENTIALS,
                message = "Username and password are required.",
            )
        }

        val requestUrl = buildPlayerApiUrl(normalizedHost, safeUsername, safePassword)
            ?: return@withContext XtreamAuthResult.Failure(
                error = XtreamAuthError.CONFIG_MISSING,
                message = "Could not build Xtream API URL.",
            )

        val request = Request.Builder()
            .url(requestUrl)
            .get()
            .header("Accept", "application/json")
            .build()

        try {
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext XtreamAuthResult.Failure(
                        error = XtreamAuthError.SERVER_ERROR,
                        message = "Server returned HTTP ${response.code}.",
                        httpCode = response.code,
                    )
                }
                parseAuthResponse(body, normalizedHost, safeUsername)
            }
        } catch (_: IOException) {
            XtreamAuthResult.Failure(
                error = XtreamAuthError.NETWORK,
                message = "Network error while contacting Xtream server.",
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            XtreamAuthResult.Failure(
                error = XtreamAuthError.INVALID_RESPONSE,
                message = "Unexpected error while parsing Xtream response.",
            )
        }
    }

    internal fun buildPlayerApiUrl(host: String, username: String, password: String): HttpUrl? {
        val base = RemoteConfig.normalizeHostUrl(host)?.toHttpUrlOrNull() ?: return null
        return base.newBuilder()
            .addPathSegment("player_api.php")
            .addQueryParameter("username", username)
            .addQueryParameter("password", password)
            .build()
    }

    internal fun parseAuthResponse(
        body: String,
        resolvedHost: String,
        fallbackUsername: String,
    ): XtreamAuthResult {
        val trimmed = body.trim()
        if (trimmed.isBlank()) {
            return XtreamAuthResult.Failure(
                error = XtreamAuthError.INVALID_RESPONSE,
                message = "Empty response from Xtream server.",
            )
        }

        val rootElement = try {
            json.parseToJsonElement(trimmed)
        } catch (_: SerializationException) {
            return XtreamAuthResult.Failure(
                error = XtreamAuthError.INVALID_RESPONSE,
                message = "Server returned invalid JSON.",
            )
        } catch (_: IllegalArgumentException) {
            return XtreamAuthResult.Failure(
                error = XtreamAuthError.INVALID_RESPONSE,
                message = "Server returned invalid JSON.",
            )
        }

        val rootObject = rootElement as? JsonObject
            ?: return XtreamAuthResult.Failure(
                error = XtreamAuthError.INVALID_RESPONSE,
                message = "Unexpected Xtream response format.",
            )

        val parsed = try {
            json.decodeFromJsonElement(XtreamAuthApiResponse.serializer(), rootObject)
        } catch (_: Exception) {
            XtreamAuthApiResponse()
        }

        val userInfo = parsed.userInfo ?: extractUserInfoFallback(rootObject)
        val serverInfo = parsed.serverInfo ?: extractServerInfoFallback(rootObject)

        if (userInfo == null) {
            val message = rootObject["message"].asString()?.trim().orEmpty()
            return XtreamAuthResult.Failure(
                error = XtreamAuthError.INVALID_RESPONSE,
                message = message.ifBlank { "Xtream response missing user info." },
            )
        }

        return mapToResult(userInfo, serverInfo, resolvedHost, fallbackUsername)
    }

    private fun mapToResult(
        userInfo: XtreamUserInfoDto,
        serverInfo: XtreamServerInfoDto?,
        resolvedHost: String,
        fallbackUsername: String,
    ): XtreamAuthResult {
        val authFlag = userInfo.auth.asInt()
        val status = normalizeStatus(userInfo.status)
        val message = userInfo.message?.trim()?.takeIf { it.isNotBlank() }
        val isAuthenticated = when {
            authFlag == 0 -> false
            authFlag == 1 -> true
            status == XtreamAuthStatus.AUTHENTICATED -> true
            status == XtreamAuthStatus.DISABLED || status == XtreamAuthStatus.EXPIRED -> false
            !userInfo.username.isNullOrBlank() && status != XtreamAuthStatus.INVALID_CREDENTIALS -> true
            else -> false
        }

        if (!isAuthenticated) {
            val error = when (status) {
                XtreamAuthStatus.DISABLED -> XtreamAuthError.ACCOUNT_DISABLED
                XtreamAuthStatus.EXPIRED -> XtreamAuthError.ACCOUNT_EXPIRED
                else -> XtreamAuthError.INVALID_CREDENTIALS
            }
            return XtreamAuthResult.Failure(
                error = error,
                message = message ?: defaultFailureMessage(error),
            )
        }

        val account = XtreamAccountInfo(
            username = userInfo.username?.trim().takeUnless { it.isNullOrBlank() } ?: fallbackUsername,
            status = status,
            expiryEpochSeconds = userInfo.expDate.asLong(),
            maxConnections = userInfo.maxConnections.asInt(),
            isTrial = parseFlexibleBoolean(userInfo.isTrial.asString()),
            activeConnections = userInfo.activeCons.asInt(),
            allowedOutputFormats = userInfo.allowedOutputFormats
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?: emptyList(),
            serverBaseUrl = buildServerBaseUrl(serverInfo, resolvedHost),
            streamBaseUrl = buildStreamBaseUrl(serverInfo, resolvedHost),
            resolvedHost = resolvedHost,
            rawMessage = message,
        )
        return XtreamAuthResult.Authenticated(account)
    }

    private fun normalizeStatus(raw: String?): XtreamAuthStatus {
        val value = raw?.trim()?.lowercase().orEmpty()
        return when {
            value.isBlank() -> XtreamAuthStatus.UNKNOWN
            value in setOf("active", "ok", "enabled", "true", "1") -> XtreamAuthStatus.AUTHENTICATED
            value in setOf("disabled", "banned", "blocked", "ban") -> XtreamAuthStatus.DISABLED
            value in setOf("expired", "expire") -> XtreamAuthStatus.EXPIRED
            value in setOf("no", "failed", "invalid", "error") -> XtreamAuthStatus.INVALID_CREDENTIALS
            else -> XtreamAuthStatus.UNKNOWN
        }
    }

    private fun defaultFailureMessage(error: XtreamAuthError): String = when (error) {
        XtreamAuthError.ACCOUNT_DISABLED -> "Xtream account is disabled."
        XtreamAuthError.ACCOUNT_EXPIRED -> "Xtream account has expired."
        XtreamAuthError.INVALID_CREDENTIALS -> "Invalid Xtream username or password."
        XtreamAuthError.NETWORK -> "Network error while contacting Xtream server."
        XtreamAuthError.INVALID_RESPONSE -> "Invalid response from Xtream server."
        XtreamAuthError.SERVER_ERROR -> "Xtream server error."
        XtreamAuthError.CONFIG_MISSING -> "Missing Xtream server configuration."
    }

    private fun buildServerBaseUrl(serverInfo: XtreamServerInfoDto?, fallbackHost: String): String {
        val fallback = RemoteConfig.normalizeHostUrl(fallbackHost) ?: fallbackHost
        val host = serverInfo?.url?.trim()?.takeIf { it.isNotBlank() } ?: return fallback
        val scheme = serverInfo.serverProtocol?.trim()?.lowercase()
            ?.takeIf { it == "http" || it == "https" }
            ?: fallback.substringBefore("://", "http")
        val port = selectPort(serverInfo, scheme)
        val normalizedHost = host.removePrefix("http://").removePrefix("https://").trim('/')
        val authority = if (port != null && ":" !in normalizedHost.substringAfterLast('/')) {
            "$normalizedHost:$port"
        } else {
            normalizedHost
        }
        return "$scheme://$authority".trimEnd('/')
    }

    private fun buildStreamBaseUrl(serverInfo: XtreamServerInfoDto?, fallbackHost: String): String =
        buildServerBaseUrl(serverInfo, fallbackHost)

    private fun selectPort(serverInfo: XtreamServerInfoDto, scheme: String): Int? {
        val raw = if (scheme == "https") serverInfo.httpsPort else serverInfo.port
        val parsed = raw?.trim()?.toIntOrNull() ?: return null
        return parsed.takeIf { it in 1..65535 && !isDefaultPort(scheme, it) }
    }

    private fun isDefaultPort(scheme: String, port: Int): Boolean =
        (scheme == "http" && port == 80) || (scheme == "https" && port == 443)

    private fun parseFlexibleBoolean(raw: String?): Boolean {
        val value = raw?.trim()?.lowercase().orEmpty()
        return value == "1" || value == "true" || value == "yes"
    }

    private fun extractUserInfoFallback(root: JsonObject): XtreamUserInfoDto? {
        val userInfoElement = root["user_info"] as? JsonObject ?: return null
        return XtreamUserInfoDto(
            username = userInfoElement["username"].asString(),
            password = userInfoElement["password"].asString(),
            message = userInfoElement["message"].asString(),
            auth = userInfoElement["auth"].asFlexibleInt(),
            status = userInfoElement["status"].asString(),
            expDate = userInfoElement["exp_date"].asFlexibleLong(),
            isTrial = userInfoElement["is_trial"].asFlexibleString(),
            activeCons = userInfoElement["active_cons"].asFlexibleInt(),
            maxConnections = userInfoElement["max_connections"].asFlexibleInt(),
            allowedOutputFormats = (userInfoElement["allowed_output_formats"] as? JsonArray)
                ?.mapNotNull { it.asString() }
                ?.filter { it.isNotBlank() },
        )
    }

    private fun extractServerInfoFallback(root: JsonObject): XtreamServerInfoDto? {
        val serverInfoElement = root["server_info"] as? JsonObject ?: return null
        return XtreamServerInfoDto(
            url = serverInfoElement["url"].asString(),
            port = serverInfoElement["port"].asString(),
            httpsPort = serverInfoElement["https_port"].asString(),
            serverProtocol = serverInfoElement["server_protocol"].asString(),
            rtmpPort = serverInfoElement["rtmp_port"].asString(),
            timezone = serverInfoElement["timezone"].asString(),
            timestampNow = serverInfoElement["timestamp_now"].asFlexibleLong(),
            timeNow = serverInfoElement["time_now"].asString(),
        )
    }
}

private fun JsonElement?.asString(): String? = when (this) {
    null, JsonNull -> null
    is JsonPrimitive -> contentOrNull ?: this.toString().removeSurrounding("\"")
    else -> this.toString()
}

private fun JsonElement?.asFlexibleInt() = this.asString()?.let { com.streamflow.iptv.domain.model.FlexibleInt(it) }

private fun JsonElement?.asFlexibleLong() = this.asString()?.let { com.streamflow.iptv.domain.model.FlexibleLong(it) }

private fun JsonElement?.asFlexibleString() = this.asString()?.let { com.streamflow.iptv.domain.model.FlexibleString(it) }

private fun com.streamflow.iptv.domain.model.FlexibleInt?.asInt(): Int? {
    val raw = this?.raw?.trim().orEmpty()
    if (raw.isBlank() || raw.equals("null", ignoreCase = true)) return null
    raw.toIntOrNull()?.let { return it }
    raw.toLongOrNull()?.let { return it.toInt() }
    raw.toDoubleOrNull()?.let { return it.toInt() }
    return null
}

private fun com.streamflow.iptv.domain.model.FlexibleLong?.asLong(): Long? {
    val raw = this?.raw?.trim().orEmpty()
    if (raw.isBlank() || raw.equals("null", ignoreCase = true)) return null
    raw.toLongOrNull()?.let { return it }
    raw.toDoubleOrNull()?.let { return it.toLong() }
    return null
}

private fun com.streamflow.iptv.domain.model.FlexibleString?.asString(): String? {
    val raw = this?.raw?.trim().orEmpty()
    if (raw.isBlank() || raw.equals("null", ignoreCase = true)) return null
    return raw
}
