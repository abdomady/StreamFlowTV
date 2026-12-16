package com.streamflow.iptv.ui.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SessionStoreTest {
    @Test
    fun updateAndClear() {
        SessionStore.clear()
        SessionStore.update(
            AccountSession(
                playlistName = "Main",
                host = "https://h",
                username = "u",
                password = "p",
                isAuthenticated = true,
            ),
        )
        assertEquals("u", SessionStore.session.value.username)
        assertEquals("Main", SessionStore.session.value.playlistName)
        SessionStore.clear()
        assertFalse(SessionStore.session.value.isAuthenticated)
        assertEquals("", SessionStore.session.value.host)
        assertEquals("", SessionStore.session.value.playlistName)
    }
}
