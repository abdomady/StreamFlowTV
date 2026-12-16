package com.streamflow.iptv.ui.account

import com.streamflow.iptv.domain.model.SyncReport
import com.streamflow.iptv.domain.model.XtreamAccountInfo
import com.streamflow.iptv.domain.model.VodSyncReport
import com.streamflow.iptv.domain.model.SeriesSyncReport
import com.streamflow.iptv.domain.service.CatalogSection

enum class AccountStatus { IDLE, LOADING, READY, ERROR }

enum class CatalogSectionStatus { IDLE, LOADING, READY, ERROR }

data class CatalogSectionSyncState(
    val status: CatalogSectionStatus = CatalogSectionStatus.IDLE,
    val errorMessage: String? = null,
)

data class AccountUiState(
    val playlistName: String = "",
    val host: String = "",
    val username: String = "",
    val password: String = "",
    val status: AccountStatus = AccountStatus.IDLE,
    val account: XtreamAccountInfo? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastSyncReport: SyncReport? = null,
    val lastVodSyncReport: VodSyncReport? = null,
    val lastSeriesSyncReport: SeriesSyncReport? = null,
    val catalogSectionStates: Map<CatalogSection, CatalogSectionSyncState> = emptyMap(),
    val isRestoring: Boolean = false,
)
