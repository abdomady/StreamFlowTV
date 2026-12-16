package com.streamflow.iptv.domain.repository

import com.streamflow.iptv.domain.model.RemoteConfig

interface RemoteConfigDataSource {
    suspend fun getActiveConfig(forceRefresh: Boolean = false): RemoteConfig
}
