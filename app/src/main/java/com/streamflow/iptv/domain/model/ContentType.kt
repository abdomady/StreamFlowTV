package com.streamflow.iptv.domain.model

enum class ContentType(val storageKey: String) {
    LIVE("LIVE"),
    VOD("VOD"),
    SERIES("SERIES");

    companion object {
        fun fromStorageKey(raw: String?): ContentType =
            entries.firstOrNull { it.storageKey == raw?.trim()?.uppercase() } ?: LIVE
    }
}
