package com.streamflow.iptv.data.remote

import android.util.JsonReader
import android.util.JsonToken
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal fun JsonElement?.asStringValue(): String? = when (this) {
    null, JsonNull -> null
    is JsonPrimitive -> contentOrNull ?: this.toString().removeSurrounding("\"")
    else -> this.toString()
}

internal fun String?.cleanString(): String? {
    val value = this?.trim().orEmpty()
    if (value.isBlank()) return null
    if (value.equals("null", ignoreCase = true) || value.equals("N/A", ignoreCase = true)) return null
    return value
}

internal fun JsonElement?.asIntValue(): Int? {
    val raw = asStringValue()?.trim().orEmpty()
    if (raw.isBlank() || raw.equals("null", ignoreCase = true) || raw.equals("N/A", ignoreCase = true)) return null
    raw.toIntOrNull()?.let { return it }
    raw.toLongOrNull()?.let { return it.toInt() }
    raw.toDoubleOrNull()?.let { return it.toInt() }
    return null
}

internal fun JsonElement?.asLongValue(): Long? {
    val raw = asStringValue()?.trim().orEmpty()
    if (raw.isBlank() || raw.equals("null", ignoreCase = true) || raw.equals("N/A", ignoreCase = true)) return null
    raw.toLongOrNull()?.let { return it }
    raw.toDoubleOrNull()?.let { return it.toLong() }
    return null
}

internal fun JsonReader.readJsonElement(): JsonElement {
    return when (peek()) {
        JsonToken.BEGIN_OBJECT -> {
            beginObject()
            val map = linkedMapOf<String, JsonElement>()
            while (hasNext()) {
                val name = nextName()
                map[name] = readJsonElement()
            }
            endObject()
            JsonObject(map)
        }
        JsonToken.BEGIN_ARRAY -> {
            beginArray()
            val items = mutableListOf<JsonElement>()
            while (hasNext()) {
                items += readJsonElement()
            }
            endArray()
            JsonArray(items)
        }
        JsonToken.STRING -> JsonPrimitive(nextString())
        JsonToken.NUMBER -> {
            val raw = nextString()
            val longValue = raw.toLongOrNull()
            when {
                longValue != null -> JsonPrimitive(longValue)
                raw.toDoubleOrNull() != null -> JsonPrimitive(raw.toDouble())
                else -> JsonPrimitive(raw)
            }
        }
        JsonToken.BOOLEAN -> JsonPrimitive(nextBoolean())
        JsonToken.NULL -> {
            nextNull()
            JsonNull
        }
        else -> {
            skipValue()
            JsonNull
        }
    }
}
