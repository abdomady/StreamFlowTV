package com.streamflow.iptv.domain.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

enum class XtreamAuthStatus {
    AUTHENTICATED,
    DISABLED,
    EXPIRED,
    INVALID_CREDENTIALS,
    UNKNOWN,
}

data class XtreamAccountInfo(
    val username: String,
    val status: XtreamAuthStatus,
    val expiryEpochSeconds: Long?,
    val maxConnections: Int?,
    val isTrial: Boolean,
    val activeConnections: Int?,
    val allowedOutputFormats: List<String>,
    val serverBaseUrl: String,
    val streamBaseUrl: String,
    val resolvedHost: String,
    val rawMessage: String? = null,
)

sealed class XtreamAuthResult {
    data class Authenticated(val account: XtreamAccountInfo) : XtreamAuthResult()

    data class Failure(
        val error: XtreamAuthError,
        val message: String,
        val httpCode: Int? = null,
    ) : XtreamAuthResult()
}

enum class XtreamAuthError {
    NETWORK,
    INVALID_CREDENTIALS,
    ACCOUNT_DISABLED,
    ACCOUNT_EXPIRED,
    INVALID_RESPONSE,
    SERVER_ERROR,
    CONFIG_MISSING,
}

@Serializable
internal data class XtreamAuthApiResponse(
    @SerialName("user_info") val userInfo: XtreamUserInfoDto? = null,
    @SerialName("server_info") val serverInfo: XtreamServerInfoDto? = null,
)

@Serializable
internal data class XtreamUserInfoDto(
    val username: String? = null,
    val password: String? = null,
    val message: String? = null,
    val auth: FlexibleInt? = null,
    val status: String? = null,
    @SerialName("exp_date") val expDate: FlexibleLong? = null,
    @SerialName("is_trial") val isTrial: FlexibleString? = null,
    @SerialName("active_cons") val activeCons: FlexibleInt? = null,
    @SerialName("max_connections") val maxConnections: FlexibleInt? = null,
    @SerialName("allowed_output_formats") val allowedOutputFormats: List<String>? = null,
)

@Serializable
internal data class XtreamServerInfoDto(
    val url: String? = null,
    val port: String? = null,
    @SerialName("https_port") val httpsPort: String? = null,
    @SerialName("server_protocol") val serverProtocol: String? = null,
    @SerialName("rtmp_port") val rtmpPort: String? = null,
    val timezone: String? = null,
    @SerialName("timestamp_now") val timestampNow: FlexibleLong? = null,
    @SerialName("time_now") val timeNow: String? = null,
)

@Serializable(with = FlexibleStringSerializer::class)
internal data class FlexibleString(val raw: String?)

@Serializable(with = FlexibleIntSerializer::class)
internal data class FlexibleInt(val raw: String?)

@Serializable(with = FlexibleLongSerializer::class)
internal data class FlexibleLong(val raw: String?)

internal object FlexibleStringSerializer : KSerializer<FlexibleString> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleString", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: FlexibleString) {
        encoder.encodeString(value.raw.orEmpty())
    }

    override fun deserialize(decoder: Decoder): FlexibleString {
        val jsonDecoder = decoder as? JsonDecoder ?: return FlexibleString(decoder.decodeString())
        return FlexibleString(jsonDecoder.decodeJsonElement().asFlexibleRaw())
    }
}

internal object FlexibleIntSerializer : KSerializer<FlexibleInt> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleInt", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: FlexibleInt) {
        encoder.encodeString(value.raw.orEmpty())
    }

    override fun deserialize(decoder: Decoder): FlexibleInt {
        val jsonDecoder = decoder as? JsonDecoder ?: return FlexibleInt(decoder.decodeString())
        return FlexibleInt(jsonDecoder.decodeJsonElement().asFlexibleRaw())
    }
}

internal object FlexibleLongSerializer : KSerializer<FlexibleLong> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleLong", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: FlexibleLong) {
        encoder.encodeString(value.raw.orEmpty())
    }

    override fun deserialize(decoder: Decoder): FlexibleLong {
        val jsonDecoder = decoder as? JsonDecoder ?: return FlexibleLong(decoder.decodeString())
        return FlexibleLong(jsonDecoder.decodeJsonElement().asFlexibleRaw())
    }
}

private fun kotlinx.serialization.json.JsonElement.asFlexibleRaw(): String? = when (this) {
    is JsonNull -> null
    is JsonPrimitive -> {
        if (isString) {
            contentOrNull
        } else {
            booleanOrNull?.toString() ?: contentOrNull ?: this.toString()
        }
    }
    else -> this.toString()
}
