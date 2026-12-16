package com.streamflow.iptv.ui.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AccountSession(
    val playlistName: String = "",
    val host: String = "",
    val username: String = "",
    val password: String = "",
    val allowedFormats: List<String> = emptyList(),
    val isAuthenticated: Boolean = false,
)

object SessionStore {
    private val mutable = MutableStateFlow(AccountSession())
    val session: StateFlow<AccountSession> = mutable.asStateFlow()

    fun update(session: AccountSession) {
        mutable.update { session }
    }

    fun clear() {
        mutable.update { AccountSession() }
    }
}
