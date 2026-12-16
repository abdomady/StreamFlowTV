package com.streamflow.iptv.ui.account

import com.streamflow.iptv.domain.model.ServerProfile
import com.streamflow.iptv.domain.model.SyncReport
import com.streamflow.iptv.domain.model.SyncResult
import com.streamflow.iptv.domain.model.VodSyncReport
import com.streamflow.iptv.domain.model.VodSyncResult
import com.streamflow.iptv.domain.model.SeriesSyncReport
import com.streamflow.iptv.domain.model.SeriesSyncResult
import com.streamflow.iptv.domain.model.XtreamAuthError
import com.streamflow.iptv.domain.service.CatalogSection
import com.streamflow.iptv.domain.service.CatalogSyncOutcome
import com.streamflow.iptv.ui.session.AccountSession

internal fun updateSectionReport(
    state: AccountUiState,
    section: CatalogSection,
    outcome: CatalogSyncOutcome.Success,
): AccountUiState = when (section) {
    CatalogSection.LIVE -> state.copy(
        lastSyncReport = SyncReport(
            categoriesUpserted = outcome.categoriesUpserted,
            categoriesDeleted = outcome.categoriesDeleted,
            channelsUpserted = outcome.itemsUpserted,
            channelsDeleted = outcome.itemsDeleted,
            invalidChannelsSkipped = 0,
        ),
    )
    CatalogSection.VOD -> state.copy(
        lastVodSyncReport = VodSyncReport(
            categoriesUpserted = outcome.categoriesUpserted,
            categoriesDeleted = outcome.categoriesDeleted,
            itemsUpserted = outcome.itemsUpserted,
            itemsDeleted = outcome.itemsDeleted,
            invalidItemsSkipped = 0,
        ),
    )
    CatalogSection.SERIES -> state.copy(
        lastSeriesSyncReport = SeriesSyncReport(
            categoriesUpserted = outcome.categoriesUpserted,
            categoriesDeleted = outcome.categoriesDeleted,
            seriesUpserted = outcome.itemsUpserted,
            seriesDeleted = outcome.itemsDeleted,
            episodesUpserted = 0,
            episodesDeleted = 0,
            invalidItemsSkipped = 0,
        ),
    )
}

internal fun CatalogSyncOutcome.toSyncResult(): SyncResult = when (this) {
    is CatalogSyncOutcome.Success -> SyncResult.Success(
        SyncReport(categoriesUpserted, categoriesDeleted, itemsUpserted, itemsDeleted, 0),
    )
    is CatalogSyncOutcome.Failure -> SyncResult.Failure(message)
}

internal fun CatalogSyncOutcome.toVodSyncResult(): VodSyncResult = when (this) {
    is CatalogSyncOutcome.Success -> VodSyncResult.Success(
        VodSyncReport(categoriesUpserted, categoriesDeleted, itemsUpserted, itemsDeleted, 0),
    )
    is CatalogSyncOutcome.Failure -> VodSyncResult.Failure(message)
}

internal fun CatalogSyncOutcome.toSeriesSyncResult(): SeriesSyncResult = when (this) {
    is CatalogSyncOutcome.Success -> SeriesSyncResult.Success(
        SeriesSyncReport(categoriesUpserted, categoriesDeleted, itemsUpserted, itemsDeleted, 0, 0, 0),
    )
    is CatalogSyncOutcome.Failure -> SeriesSyncResult.Failure(message)
}

internal fun XtreamAuthError.shouldClearSavedProfile(): Boolean = when (this) {
    XtreamAuthError.INVALID_CREDENTIALS,
    XtreamAuthError.ACCOUNT_DISABLED,
    XtreamAuthError.ACCOUNT_EXPIRED,
    XtreamAuthError.CONFIG_MISSING -> true
    else -> false
}

internal fun ServerProfile.toSession(): AccountSession = AccountSession(
    playlistName = playlistName,
    host = host,
    username = username,
    password = password,
    allowedFormats = allowedFormats,
    isAuthenticated = true,
)
