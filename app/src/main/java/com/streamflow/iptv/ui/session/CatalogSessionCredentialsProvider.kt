package com.streamflow.iptv.ui.session

import com.streamflow.iptv.domain.service.CatalogCredentials
import com.streamflow.iptv.domain.service.CatalogCredentialsProvider

object CatalogSessionCredentialsProvider : CatalogCredentialsProvider {
    override fun current(): CatalogCredentials? {
        val session = SessionStore.session.value
        if (!session.isAuthenticated || session.username.isBlank() || session.password.isBlank()) return null
        val host = session.host.trim().takeIf { it.isNotBlank() } ?: return null
        return CatalogCredentials(host, session.username, session.password)
    }
}
