package com.streamflow.iptv.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteConfigTest {

    @Test
    fun `normalizeHostUrl trims trailing slashes and defaults to http`() {
        assertEquals("http://panel.example.com:8080", RemoteConfig.normalizeHostUrl("panel.example.com:8080/"))
        assertEquals("http://panel.example.com", RemoteConfig.normalizeHostUrl("panel.example.com"))
        assertEquals("http://panel.example.com:8080", RemoteConfig.normalizeHostUrl("http://panel.example.com:8080///"))
        assertEquals("https://secure.example.com", RemoteConfig.normalizeHostUrl("https://secure.example.com/"))
    }

    @Test
    fun `normalizeHostUrl accepts bracketed ipv6 with port`() {
        assertEquals("http://[::1]:8080", RemoteConfig.normalizeHostUrl("[::1]:8080"))
        assertEquals("https://[2001:db8::1]:443/path", RemoteConfig.normalizeHostUrl("https://[2001:db8::1]:443/path///"))
        assertEquals("http://[::1]", RemoteConfig.normalizeHostUrl("[::1]"))
        assertNull(RemoteConfig.normalizeHostUrl("[example]:8080"))
        assertNull(RemoteConfig.normalizeHostUrl("[::1]:"))
        assertNull(RemoteConfig.normalizeHostUrl("[::1]extra"))
    }

    @Test
    fun `normalizeHostUrl rejects blank values`() {
        assertNull(RemoteConfig.normalizeHostUrl(""))
        assertNull(RemoteConfig.normalizeHostUrl("   "))
        assertNull(RemoteConfig.normalizeHostUrl(null))
    }

    @Test
    fun `normalized config de-duplicates backup hosts and keeps fallback`() {
        val config = RemoteConfig(
            activeHost = "https://main.example.com/",
            backupHosts = listOf("https://main.example.com", "http://backup.example.com/", "bad://"),
            userAgent = " ",
        ).normalized()

        assertEquals("https://main.example.com", config.activeHost)
        assertEquals(listOf("http://backup.example.com"), config.backupHosts)
        assertEquals(RemoteConfig.DEFAULT_USER_AGENT, config.userAgent)
    }
}
