package com.streamflow.iptv.ui.live

import com.streamflow.iptv.domain.model.LiveCategory
import com.streamflow.iptv.domain.model.LiveChannel

enum class LiveBrowseStatus { LOADING, READY, EMPTY, ERROR }

data class LiveBrowseUiState(
    val status: LiveBrowseStatus = LiveBrowseStatus.LOADING,
    val categories: List<LiveCategory> = emptyList(),
    val selectedCategoryId: String? = null,
    val query: String = "",
    val selectedChannel: LiveChannel? = null,
    val favoriteStreamIds: Set<Int> = emptySet(),
    val recentStreamIds: Set<Int> = emptySet(),
    val errorMessage: String? = null,
    val playbackMessage: String? = null,
    val isRefreshing: Boolean = false,
    val refreshMessage: String? = null,
)
