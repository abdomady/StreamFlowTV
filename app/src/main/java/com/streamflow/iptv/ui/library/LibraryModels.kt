package com.streamflow.iptv.ui.library

import com.streamflow.iptv.domain.model.LibraryItem

enum class LibrarySection(val label: String) {
    FAVORITES("Favorites"),
    RECENT("Recently Watched"),
}

enum class LibraryStatus { LOADING, READY, ERROR }

data class LibraryUiState(
    val section: LibrarySection = LibrarySection.FAVORITES,
    val favorites: List<LibraryItem> = emptyList(),
    val recent: List<LibraryItem> = emptyList(),
    val selected: LibraryItem? = null,
    val status: LibraryStatus = LibraryStatus.LOADING,
    val errorMessage: String? = null,
) {
    val visibleItems: List<LibraryItem>
        get() = if (section == LibrarySection.FAVORITES) favorites else recent
}
