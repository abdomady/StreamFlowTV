package com.streamflow.iptv.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Test

class AppShellNavigationTest {
    @Test
    fun playerBackReturnsToOriginatingCatalog() {
        assertEquals(RootDestination.BROWSE, playerBackDestination(RootDestination.BROWSE, true))
        assertEquals(RootDestination.VOD, playerBackDestination(RootDestination.VOD, true))
        assertEquals(RootDestination.SERIES, playerBackDestination(RootDestination.SERIES, true))
        assertEquals(RootDestination.ACCOUNT, playerBackDestination(RootDestination.VOD, false))
    }

    @Test
    fun libraryLivePlaybackKeepsLibraryOrigin() {
        assertEquals(RootDestination.LIBRARY, playerBackDestination(RootDestination.LIBRARY, true))
    }
}
