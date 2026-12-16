package com.streamflow.iptv.player

import android.content.Context

/**
 * Minimal process-level app context holder for player factories that require Context.
 * Initialized from [com.streamflow.iptv.StreamFlowTvApp] (or first player manager creation).
 */
object PlayerContextProvider {
    @Volatile
    private var appContext: Context? = null

    @Synchronized
    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    fun require(): Context = checkNotNull(appContext) {
        "PlayerContextProvider.init(context) must be called before creating player data sources."
    }
}
