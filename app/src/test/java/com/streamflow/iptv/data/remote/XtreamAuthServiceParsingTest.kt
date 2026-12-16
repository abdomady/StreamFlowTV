package com.streamflow.iptv.data.remote

import com.streamflow.iptv.domain.model.XtreamAuthError
import com.streamflow.iptv.domain.model.XtreamAuthResult
import com.streamflow.iptv.domain.model.XtreamAuthStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XtreamAuthServiceParsingTest {

    private val service = XtreamAuthService()

    @Test
    fun `parseAuthResponse handles mixed numeric and string types`() {
        val body = """
            {
              "user_info": {
                "username": "demo",
                "password": "pass",
                "message": "Welcome",
                "auth": 1,
                "status": "Active",
                "exp_date": "1735689600",
                "is_trial": "0",
                "active_cons": "2",
                "max_connections": "4",
                "allowed_output_formats": ["m3u8", "ts"]
              },
              "server_info": {
                "url": "portal.example.com",
                "port": "8080",
                "https_port": "8443",
                "server_protocol": "http",
                "timezone": "UTC"
              }
            }
        """.trimIndent()

        val result = service.parseAuthResponse(
            body = body,
            resolvedHost = "http://fallback.example.com:8080",
            fallbackUsername = "fallback",
        )

        assertTrue(result is XtreamAuthResult.Authenticated)
        val account = (result as XtreamAuthResult.Authenticated).account
        assertEquals("demo", account.username)
        assertEquals(XtreamAuthStatus.AUTHENTICATED, account.status)
        assertEquals(1735689600L, account.expiryEpochSeconds)
        assertEquals(2, account.activeConnections)
        assertEquals(4, account.maxConnections)
        assertEquals(false, account.isTrial)
        assertEquals(listOf("m3u8", "ts"), account.allowedOutputFormats)
        assertEquals("http://portal.example.com:8080", account.serverBaseUrl)
    }

    @Test
    fun `parseAuthResponse handles null and N A-like inconsistent values safely`() {
        val body = """
            {
              "user_info": {
                "username": "demo2",
                "auth": "1",
                "status": null,
                "exp_date": null,
                "is_trial": "N/A",
                "active_cons": "N/A",
                "max_connections": null,
                "allowed_output_formats": null
              },
              "server_info": {
                "url": null,
                "port": null,
                "server_protocol": null
              }
            }
        """.trimIndent()

        val result = service.parseAuthResponse(
            body = body,
            resolvedHost = "https://fallback.example.com",
            fallbackUsername = "fallback2",
        )

        assertTrue(result is XtreamAuthResult.Authenticated)
        val account = (result as XtreamAuthResult.Authenticated).account
        assertEquals("demo2", account.username)
        assertEquals(XtreamAuthStatus.UNKNOWN, account.status)
        assertEquals(null, account.expiryEpochSeconds)
        assertEquals(null, account.activeConnections)
        assertEquals(null, account.maxConnections)
        assertEquals(false, account.isTrial)
        assertEquals(emptyList<String>(), account.allowedOutputFormats)
        assertEquals("https://fallback.example.com", account.serverBaseUrl)
    }

    @Test
    fun `parseAuthResponse returns invalid credentials when auth fails`() {
        val body = """
            {
              "user_info": {
                "auth": 0,
                "status": "Disabled",
                "message": "Bad credentials"
              }
            }
        """.trimIndent()

        val result = service.parseAuthResponse(
            body = body,
            resolvedHost = "http://fallback.example.com",
            fallbackUsername = "fallback",
        )

        assertTrue(result is XtreamAuthResult.Failure)
        val failure = result as XtreamAuthResult.Failure
        assertEquals(XtreamAuthError.ACCOUNT_DISABLED, failure.error)
        assertEquals("Bad credentials", failure.message)
    }
}
