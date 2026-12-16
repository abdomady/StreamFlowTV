package com.streamflow.iptv.domain.repository

import com.streamflow.iptv.domain.model.ServerProfile

interface ServerProfileRepository {
    suspend fun loadActiveProfile(): ServerProfile?

    suspend fun saveActiveProfile(profile: ServerProfile)

    suspend fun clearActiveProfile()
}
