package com.streamflow.iptv.ui.account

import com.streamflow.iptv.domain.model.ServerProfile
import com.streamflow.iptv.domain.model.SyncReport
import com.streamflow.iptv.domain.model.SyncResult
import com.streamflow.iptv.domain.model.XtreamAccountInfo
import com.streamflow.iptv.domain.model.XtreamAuthError
import com.streamflow.iptv.domain.model.XtreamAuthResult
import com.streamflow.iptv.domain.model.XtreamAuthStatus
import com.streamflow.iptv.domain.model.VodSyncReport
import com.streamflow.iptv.domain.model.VodSyncResult
import com.streamflow.iptv.domain.model.SeriesSyncReport
import com.streamflow.iptv.domain.model.SeriesSyncResult
import com.streamflow.iptv.domain.service.CatalogSection
import com.streamflow.iptv.ui.session.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Test
    fun signInAndSync_alsoRunsVodAndSeriesCatalogs() = runTest(dispatcher) {
        val calls = mutableListOf<String>()
        val vm = AccountViewModel(
            authenticate = { _, _, _, _ -> XtreamAuthResult.Authenticated(account("https://host.example", "u1")) },
            syncCatalog = { _, _, _, _ -> SyncResult.Success(SyncReport(1, 0, 1, 0, 0)) },
            loadProfile = { null },
            saveProfile = {},
            clearProfile = {},
            syncVodCatalog = { _, _, _, _ ->
                calls += "vod"
                VodSyncResult.Success(VodSyncReport(1, 0, 2, 0, 0))
            },
            syncSeriesCatalog = { _, _, _, _ ->
                calls += "series"
                SeriesSyncResult.Success(SeriesSyncReport(1, 0, 2, 0, 3, 0, 0))
            },
        )
        vm.onPlaylistNameChange("Main")
        vm.onHostChange("https://host.example")
        vm.onUsernameChange("u1")
        vm.onPasswordChange("p1")
        vm.signInAndSync()
        advanceUntilIdle()
        assertEquals(listOf("vod", "series"), calls)
        assertEquals(AccountStatus.READY, vm.uiState.value.status)
    }

    @Test
    fun signInAndSync_sectionFailureIsIsolatedAndRefreshRecoversOnlyThatSection() = runTest(dispatcher) {
        var vodShouldFail = true
        val liveCalls = mutableListOf<String>()
        val vodCalls = mutableListOf<String>()
        val vm = AccountViewModel(
            authenticate = { _, _, _, _ -> XtreamAuthResult.Authenticated(account("https://host.example", "u1")) },
            syncCatalog = { _, _, _, _ ->
                liveCalls += "live"
                SyncResult.Success(SyncReport(1, 0, 1, 0, 0))
            },
            loadProfile = { null },
            saveProfile = {},
            clearProfile = {},
            syncVodCatalog = { _, _, _, _ ->
                vodCalls += "vod"
                if (vodShouldFail) VodSyncResult.Failure("VOD offline")
                else VodSyncResult.Success(VodSyncReport(1, 0, 2, 0, 0))
            },
            syncSeriesCatalog = { _, _, _, _ -> SeriesSyncResult.Success(SeriesSyncReport(1, 0, 2, 0, 3, 0, 0)) },
        )
        vm.onPlaylistNameChange("Main")
        vm.onHostChange("https://host.example")
        vm.onUsernameChange("u1")
        vm.onPasswordChange("p1")
        vm.signInAndSync()
        advanceUntilIdle()

        val failedState = vm.uiState.value
        assertEquals(AccountStatus.READY, failedState.status)
        assertNull(failedState.errorMessage)
        assertEquals(CatalogSectionStatus.ERROR, failedState.catalogSectionStates[CatalogSection.VOD]?.status)
        assertEquals(CatalogSectionStatus.READY, failedState.catalogSectionStates[CatalogSection.LIVE]?.status)
        assertEquals(CatalogSectionStatus.READY, failedState.catalogSectionStates[CatalogSection.SERIES]?.status)
        assertTrue(SessionStore.session.value.isAuthenticated)

        vodShouldFail = false
        vm.refreshSection(CatalogSection.VOD)
        advanceUntilIdle()

        val recovered = vm.uiState.value
        assertEquals(AccountStatus.READY, recovered.status)
        assertEquals(CatalogSectionStatus.READY, recovered.catalogSectionStates[CatalogSection.VOD]?.status)
        assertNull(recovered.catalogSectionStates[CatalogSection.VOD]?.errorMessage)
        assertEquals(1, liveCalls.size)
        assertEquals(2, vodCalls.size)
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        SessionStore.clear()
    }

    @After
    fun tearDown() {
        SessionStore.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun signInAndSync_successUpdatesSessionAndState() = runTest(dispatcher) {
        var saved: ServerProfile? = null
        val vm = AccountViewModel(
            authenticate = { _, _, _, _ -> XtreamAuthResult.Authenticated(account("https://host.example", "u1")) },
            syncCatalog = { _, _, _, _ -> SyncResult.Success(SyncReport(1, 1, 2, 0, 0)) },
            loadProfile = { null },
            saveProfile = { saved = it },
            clearProfile = {},
            nowEpochMs = { 99L },
        )

        vm.onPlaylistNameChange("Main Playlist")
        vm.onHostChange("https://host.example")
        vm.onUsernameChange("u1")
        vm.onPasswordChange("p1")
        vm.signInAndSync()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(AccountStatus.READY, state.status)
        assertEquals("Sync complete.", state.statusMessage)
        assertNull(state.errorMessage)
        assertTrue(SessionStore.session.value.isAuthenticated)
        assertEquals("Main Playlist", SessionStore.session.value.playlistName)
        assertEquals("https://host.example", SessionStore.session.value.host)
        assertEquals("u1", SessionStore.session.value.username)
        assertEquals(99L, saved?.lastUsedEpochMs)
    }

    @Test
    fun signInAndSync_profileSaveFailureDoesNotAuthenticateSession() = runTest(dispatcher) {
        val vm = AccountViewModel(
            authenticate = { _, _, _, _ -> XtreamAuthResult.Authenticated(account("https://host.example", "u1")) },
            syncCatalog = { _, _, _, _ -> error("sync must not run") },
            loadProfile = { null },
            saveProfile = { error("keystore unavailable") },
            clearProfile = {},
        )

        vm.onPlaylistNameChange("Main Playlist")
        vm.onHostChange("https://host.example")
        vm.onUsernameChange("u1")
        vm.onPasswordChange("p1")
        vm.signInAndSync()
        advanceUntilIdle()

        assertEquals(AccountStatus.ERROR, vm.uiState.value.status)
        assertTrue(vm.uiState.value.errorMessage?.contains("could not be saved") == true)
        assertFalse(SessionStore.session.value.isAuthenticated)
    }

    @Test
    fun signInAndSync_normalizesHostPortForAuthAndSync() = runTest(dispatcher) {
        var authHost: String? = null
        var syncHost: String? = null
        val vm = AccountViewModel(
            authenticate = { host, _, _, _ ->
                authHost = host
                XtreamAuthResult.Authenticated(account(host, "u2"))
            },
            syncCatalog = { host, _, _, _ ->
                syncHost = host
                SyncResult.Success(SyncReport(0, 0, 0, 0, 0))
            },
            loadProfile = { null },
            saveProfile = {},
            clearProfile = {},
        )

        vm.onPlaylistNameChange("Port Playlist")
        vm.onHostChange("panel.example.com:8080/")
        vm.onUsernameChange("u2")
        vm.onPasswordChange("p2")
        vm.signInAndSync()
        advanceUntilIdle()

        assertEquals("http://panel.example.com:8080", authHost)
        assertEquals(authHost, syncHost)
        assertEquals("Port Playlist", SessionStore.session.value.playlistName)
        assertEquals("http://panel.example.com:8080", SessionStore.session.value.host)
        assertEquals(AccountStatus.READY, vm.uiState.value.status)
    }

    @Test
    fun signInAndSync_invalidHostDoesNotCallNetwork() = runTest(dispatcher) {
        var authCalls = 0
        val vm = AccountViewModel(
            authenticate = { _, _, _, _ ->
                authCalls++
                XtreamAuthResult.Failure(XtreamAuthError.CONFIG_MISSING, "unexpected")
            },
            syncCatalog = { _, _, _, _ -> error("sync must not run") },
            loadProfile = { null },
            saveProfile = {},
            clearProfile = {},
        )

        vm.onPlaylistNameChange("Bad Host")
        vm.onHostChange("bad://panel.example.com")
        vm.onUsernameChange("u")
        vm.onPasswordChange("p")
        vm.signInAndSync()
        advanceUntilIdle()

        assertEquals(AccountStatus.ERROR, vm.uiState.value.status)
        assertTrue(vm.uiState.value.errorMessage?.contains("valid server host") == true)
        assertEquals(0, authCalls)
        assertFalse(SessionStore.session.value.isAuthenticated)
    }

    @Test
    fun signInAndSync_authFailureSetsErrorAndClearsSession() = runTest(dispatcher) {
        SessionStore.update(
            com.streamflow.iptv.ui.session.AccountSession(
                playlistName = "Old",
                host = "h",
                username = "old",
                password = "p",
                isAuthenticated = true,
            ),
        )
        var cleared = false
        val vm = AccountViewModel(
            authenticate = { _, _, _, _ -> XtreamAuthResult.Failure(XtreamAuthError.INVALID_CREDENTIALS, "bad creds") },
            syncCatalog = { _, _, _, _ -> error("sync must not run") },
            loadProfile = { null },
            saveProfile = {},
            clearProfile = { cleared = true },
        )

        vm.onPlaylistNameChange("Retry")
        vm.onHostChange("host.example.com")
        vm.onUsernameChange("u")
        vm.onPasswordChange("p")
        vm.signInAndSync()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(AccountStatus.ERROR, state.status)
        assertEquals("bad creds", state.errorMessage)
        assertFalse(SessionStore.session.value.isAuthenticated)
        assertTrue(cleared)
    }

    @Test
    fun signInAndSync_transientAuthFailureKeepsSavedProfileAndSession() = runTest(dispatcher) {
        SessionStore.update(
            com.streamflow.iptv.ui.session.AccountSession(
                playlistName = "Existing",
                host = "http://existing.example",
                username = "old",
                password = "p",
                isAuthenticated = true,
            ),
        )
        var cleared = false
        val vm = AccountViewModel(
            authenticate = { _, _, _, _ -> XtreamAuthResult.Failure(XtreamAuthError.NETWORK, "offline") },
            syncCatalog = { _, _, _, _ -> error("sync must not run") },
            loadProfile = { null },
            saveProfile = {},
            clearProfile = { cleared = true },
        )

        vm.onPlaylistNameChange("Retry")
        vm.onHostChange("host.example.com")
        vm.onUsernameChange("u")
        vm.onPasswordChange("p")
        vm.signInAndSync()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(AccountStatus.ERROR, state.status)
        assertEquals("offline", state.errorMessage)
        assertFalse(cleared)
        assertTrue(SessionStore.session.value.isAuthenticated)
        assertEquals("Existing", SessionStore.session.value.playlistName)
    }

    @Test
    fun restoreSavedProfile_successRestoresSession() = runTest(dispatcher) {
        val vm = AccountViewModel(
            authenticate = { _, _, _, _ -> XtreamAuthResult.Authenticated(account("http://panel.example.com:8080", "u1")) },
            syncCatalog = { _, _, _, _ -> error("not used") },
            loadProfile = {
                ServerProfile("Main", "http://panel.example.com:8080", "u1", "p1", listOf("m3u8"), 1L)
            },
            saveProfile = {},
            clearProfile = {},
            nowEpochMs = { 55L },
        )

        vm.restoreSavedProfile()
        advanceUntilIdle()

        assertTrue(SessionStore.session.value.isAuthenticated)
        assertEquals("http://panel.example.com:8080", SessionStore.session.value.host)
        assertEquals(AccountStatus.READY, vm.uiState.value.status)
    }

    @Test
    fun restoreSavedProfile_invalidAuthClearsSavedProfile() = runTest(dispatcher) {
        var cleared = false
        val vm = AccountViewModel(
            authenticate = { _, _, _, _ -> XtreamAuthResult.Failure(XtreamAuthError.INVALID_CREDENTIALS, "bad creds") },
            syncCatalog = { _, _, _, _ -> error("not used") },
            loadProfile = { ServerProfile("Main", "http://panel.example.com:8080", "u1", "p1") },
            saveProfile = {},
            clearProfile = { cleared = true },
        )

        vm.restoreSavedProfile()
        advanceUntilIdle()

        assertTrue(cleared)
        assertFalse(SessionStore.session.value.isAuthenticated)
        assertEquals(AccountStatus.ERROR, vm.uiState.value.status)
    }

    @Test
    fun restoreSavedProfile_networkFailureKeepsSavedProfile() = runTest(dispatcher) {
        var cleared = false
        val vm = AccountViewModel(
            authenticate = { _, _, _, _ -> XtreamAuthResult.Failure(XtreamAuthError.NETWORK, "offline") },
            syncCatalog = { _, _, _, _ -> error("not used") },
            loadProfile = { ServerProfile("Main", "http://panel.example.com:8080", "u1", "p1") },
            saveProfile = {},
            clearProfile = { cleared = true },
        )

        vm.restoreSavedProfile()
        advanceUntilIdle()

        assertFalse(cleared)
        assertFalse(SessionStore.session.value.isAuthenticated)
        assertEquals(AccountStatus.ERROR, vm.uiState.value.status)
        assertEquals("offline", vm.uiState.value.errorMessage)
    }

    private fun account(host: String, username: String) = XtreamAccountInfo(
        username = username,
        status = XtreamAuthStatus.AUTHENTICATED,
        expiryEpochSeconds = null,
        maxConnections = 1,
        isTrial = false,
        activeConnections = 0,
        allowedOutputFormats = listOf("m3u8", "ts"),
        serverBaseUrl = host,
        streamBaseUrl = host,
        resolvedHost = host,
    )
}
