package com.streamflow.iptv.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.streamflow.iptv.domain.model.RemoteConfig
import com.streamflow.iptv.domain.model.ServerProfile
import com.streamflow.iptv.domain.model.SyncReport
import com.streamflow.iptv.domain.model.SyncResult
import com.streamflow.iptv.domain.model.XtreamAuthError
import com.streamflow.iptv.domain.model.XtreamAuthResult
import com.streamflow.iptv.domain.model.VodSyncReport
import com.streamflow.iptv.domain.model.VodSyncResult
import com.streamflow.iptv.domain.model.SeriesSyncReport
import com.streamflow.iptv.domain.model.SeriesSyncResult
import com.streamflow.iptv.domain.repository.ServerProfileRepository
import com.streamflow.iptv.domain.service.CatalogCredentials
import com.streamflow.iptv.domain.service.CatalogCredentialsProvider
import com.streamflow.iptv.domain.service.CatalogSection
import com.streamflow.iptv.domain.service.CatalogSyncCoordinator
import com.streamflow.iptv.domain.service.CatalogSyncOutcome
import com.streamflow.iptv.domain.usecase.AuthenticateXtreamUseCase
import com.streamflow.iptv.ui.session.CatalogSessionCredentialsProvider
import com.streamflow.iptv.ui.session.SessionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AccountViewModel(
    private val authenticate: suspend (String, String, String, Boolean) -> XtreamAuthResult,
    private val syncCatalog: suspend (String, String, String, Boolean) -> SyncResult,
    private val loadProfile: suspend () -> ServerProfile?,
    private val saveProfile: suspend (ServerProfile) -> Unit,
    private val clearProfile: suspend () -> Unit,
    private val nowEpochMs: () -> Long = { System.currentTimeMillis() },
    private val syncVodCatalog: suspend (String, String, String, Boolean) -> VodSyncResult = { _, _, _, _ ->
        VodSyncResult.Success(VodSyncReport(0, 0, 0, 0, 0))
    },
    private val syncSeriesCatalog: suspend (String, String, String, Boolean) -> SeriesSyncResult = { _, _, _, _ ->
        SeriesSyncResult.Success(SeriesSyncReport(0, 0, 0, 0, 0, 0, 0))
    },
    private val credentialsProvider: CatalogCredentialsProvider = CatalogSessionCredentialsProvider,
) : ViewModel() {

    private val mutable = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = mutable.asStateFlow()

    fun onPlaylistNameChange(value: String) = mutable.update { it.copy(playlistName = value, errorMessage = null) }
    fun onHostChange(value: String) = mutable.update { it.copy(host = value, errorMessage = null) }
    fun onUsernameChange(value: String) = mutable.update { it.copy(username = value, errorMessage = null) }
    fun onPasswordChange(value: String) = mutable.update { it.copy(password = value, errorMessage = null) }

    fun restoreSavedProfile() {
        if (mutable.value.isRestoring || SessionStore.session.value.isAuthenticated) return
        viewModelScope.launch {
            mutable.update { it.copy(isRestoring = true, statusMessage = "Restoring saved server...", errorMessage = null) }
            val profile = try {
                loadProfile()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                null
            }
            if (profile == null) {
                mutable.update { it.copy(isRestoring = false, statusMessage = null) }
                return@launch
            }
            mutable.update {
                it.copy(
                    playlistName = profile.playlistName,
                    host = profile.host,
                    username = profile.username,
                    password = profile.password,
                )
            }
            when (val auth = authenticate(profile.host, profile.username, profile.password, true)) {
                is XtreamAuthResult.Authenticated -> {
                    val resolvedHost = auth.account.resolvedHost.takeIf { it.isNotBlank() } ?: profile.host
                    val restored = profile.copy(
                        host = resolvedHost,
                        allowedFormats = auth.account.allowedOutputFormats,
                        lastUsedEpochMs = nowEpochMs(),
                    )
                    val saveError = persistProfile(restored)
                    if (saveError != null) {
                        mutable.update {
                            it.copy(
                                status = AccountStatus.ERROR,
                                statusMessage = null,
                                errorMessage = "Saved server could not be persisted. Try again.",
                                isRestoring = false,
                            )
                        }
                        return@launch
                    }
                    SessionStore.update(restored.toSession())
                    mutable.update {
                        it.copy(
                            account = auth.account,
                            status = AccountStatus.READY,
                            statusMessage = "Saved server restored.",
                            errorMessage = null,
                            isRestoring = false,
                        )
                    }
                }
                is XtreamAuthResult.Failure -> {
                    if (auth.error.shouldClearSavedProfile()) {
                        clearProfileSafely()
                        SessionStore.clear()
                    }
                    mutable.update {
                        it.copy(
                            status = AccountStatus.ERROR,
                            errorMessage = auth.message,
                            statusMessage = null,
                            account = null,
                            isRestoring = false,
                        )
                    }
                }
            }
        }
    }

    fun signInAndSync() {
        val playlistName = mutable.value.playlistName.trim()
        val host = RemoteConfig.normalizeHostUrl(mutable.value.host)
        val username = mutable.value.username.trim()
        val password = mutable.value.password.trim()
        if (playlistName.isBlank() || username.isBlank() || password.isBlank()) {
            mutable.update { it.copy(status = AccountStatus.ERROR, errorMessage = "Playlist name, username, and password are required.") }
            return
        }
        if (host == null) {
            mutable.update { it.copy(status = AccountStatus.ERROR, errorMessage = "Enter a valid server host, for example panel.example.com:8080.") }
            return
        }
        viewModelScope.launch {
            mutable.update { it.copy(status = AccountStatus.LOADING, errorMessage = null, statusMessage = "Checking server...") }
            when (val auth = authenticate(host, username, password, true)) {
                is XtreamAuthResult.Failure -> {
                    val invalidAuth = auth.error.shouldClearSavedProfile()
                    if (invalidAuth) {
                        clearProfileSafely()
                        SessionStore.clear()
                    }
                    mutable.update {
                        it.copy(
                            status = AccountStatus.ERROR,
                            errorMessage = auth.message,
                            statusMessage = null,
                            account = if (invalidAuth) null else it.account,
                        )
                    }
                }
                is XtreamAuthResult.Authenticated -> {
                    val resolvedHost = auth.account.resolvedHost.takeIf { it.isNotBlank() } ?: host
                    val profile = ServerProfile(
                        playlistName = playlistName,
                        host = resolvedHost,
                        username = auth.account.username.ifBlank { username },
                        password = password,
                        allowedFormats = auth.account.allowedOutputFormats,
                        lastUsedEpochMs = nowEpochMs(),
                    )
                    val saveError = persistProfile(profile)
                    if (saveError != null) {
                        mutable.update {
                            it.copy(
                                status = AccountStatus.ERROR,
                                statusMessage = null,
                                errorMessage = "Server verified, but the profile could not be saved. Try again.",
                            )
                        }
                        return@launch
                    }
                    SessionStore.update(profile.toSession())
                    mutable.update {
                        it.copy(
                            account = auth.account,
                            status = AccountStatus.READY,
                            statusMessage = "Loading categories...",
                            errorMessage = null,
                            catalogSectionStates = allSectionsLoading(),
                        )
                    }
                    syncSectionsConcurrently(host, username, password)
                }
            }
        }
    }

    fun refreshSection(section: CatalogSection) {
        val credentials = credentialsProvider.current() ?: return
        viewModelScope.launch { syncOneSection(section, credentials.host, credentials.username, credentials.password) }
    }

    private suspend fun syncSectionsConcurrently(host: String, username: String, password: String) {
        val results = coroutineScope {
            listOf(
                async { syncOneSection(CatalogSection.LIVE, host, username, password) },
                async { syncOneSection(CatalogSection.VOD, host, username, password) },
                async { syncOneSection(CatalogSection.SERIES, host, username, password) },
            ).awaitAll()
        }
        val failed = results.any { !it }
        mutable.update {
            it.copy(
                statusMessage = if (failed) "Some catalogs need attention." else "Sync complete.",
                errorMessage = null,
            )
        }
    }

    private suspend fun syncOneSection(section: CatalogSection, host: String, username: String, password: String): Boolean {
        updateSection(section, CatalogSectionStatus.LOADING, null)
        val outcome = when (section) {
            CatalogSection.LIVE -> when (val result = syncCatalog(host, username, password, false)) {
                is SyncResult.Success -> CatalogSyncOutcome.Success(
                    categoriesUpserted = result.report.categoriesUpserted,
                    categoriesDeleted = result.report.categoriesDeleted,
                )
                is SyncResult.Failure -> CatalogSyncOutcome.Failure(result.message)
            }
            CatalogSection.VOD -> when (val result = syncVodCatalog(host, username, password, false)) {
                is VodSyncResult.Success -> CatalogSyncOutcome.Success(
                    categoriesUpserted = result.report.categoriesUpserted,
                    categoriesDeleted = result.report.categoriesDeleted,
                )
                is VodSyncResult.Failure -> CatalogSyncOutcome.Failure(result.message)
            }
            CatalogSection.SERIES -> when (val result = syncSeriesCatalog(host, username, password, false)) {
                is SeriesSyncResult.Success -> CatalogSyncOutcome.Success(
                    categoriesUpserted = result.report.categoriesUpserted,
                    categoriesDeleted = result.report.categoriesDeleted,
                )
                is SeriesSyncResult.Failure -> CatalogSyncOutcome.Failure(result.message)
            }
        }
        return when (outcome) {
            is CatalogSyncOutcome.Success -> {
                applySectionReport(section, outcome)
                updateSection(section, CatalogSectionStatus.READY, null)
                true
            }
            is CatalogSyncOutcome.Failure -> {
                updateSection(section, CatalogSectionStatus.ERROR, outcome.message)
                false
            }
        }
    }

    private fun applySectionReport(section: CatalogSection, outcome: CatalogSyncOutcome.Success) {
        mutable.update { state -> updateSectionReport(state, section, outcome) }
    }

    private fun updateSection(section: CatalogSection, status: CatalogSectionStatus, message: String?) {
        mutable.update { state ->
            state.copy(catalogSectionStates = state.catalogSectionStates + (section to CatalogSectionSyncState(status, message)))
        }
    }

    private fun allSectionsLoading(): Map<CatalogSection, CatalogSectionSyncState> = CatalogSection.entries.associateWith {
        CatalogSectionSyncState(CatalogSectionStatus.LOADING)
    }

    fun clearError() = mutable.update { it.copy(errorMessage = null) }

    private suspend fun persistProfile(profile: ServerProfile): Throwable? = try {
        saveProfile(profile)
        null
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        error
    }

    private suspend fun clearProfileSafely() {
        try {
            clearProfile()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // Keep the in-memory session cleared even if cleanup cannot remove the file.
        }
    }

    class Factory(
        private val authUseCase: AuthenticateXtreamUseCase,
        private val serverProfileRepository: ServerProfileRepository,
        private val catalogSync: CatalogSyncCoordinator,
        private val credentialsProvider: CatalogCredentialsProvider = CatalogSessionCredentialsProvider,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AccountViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return AccountViewModel(
                    authenticate = { host, username, password, force -> authUseCase(username, password, force, host) },
                    syncCatalog = { host, username, password, _ ->
                        catalogSync.syncCategories(CatalogCredentials(host, username, password), CatalogSection.LIVE).toSyncResult()
                    },
                    syncVodCatalog = { host, username, password, _ ->
                        catalogSync.syncCategories(CatalogCredentials(host, username, password), CatalogSection.VOD).toVodSyncResult()
                    },
                    syncSeriesCatalog = { host, username, password, _ ->
                        catalogSync.syncCategories(CatalogCredentials(host, username, password), CatalogSection.SERIES).toSeriesSyncResult()
                    },
                    loadProfile = { serverProfileRepository.loadActiveProfile() },
                    saveProfile = { serverProfileRepository.saveActiveProfile(it) },
                    clearProfile = { serverProfileRepository.clearActiveProfile() },
                    credentialsProvider = credentialsProvider,
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}

