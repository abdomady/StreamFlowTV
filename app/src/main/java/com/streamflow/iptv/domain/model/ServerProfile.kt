package com.streamflow.iptv.domain.model

data class ServerProfile(
    val playlistName: String,
    val host: String,
    val username: String,
    val password: String,
    val allowedFormats: List<String> = emptyList(),
    val lastUsedEpochMs: Long = 0L,
)
