package com.streamflow.iptv.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.streamflow.iptv.domain.model.LibraryItem
import com.streamflow.iptv.domain.model.LibraryKey
import com.streamflow.iptv.domain.repository.UserLibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(
    private val repository: UserLibraryRepository,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {
    private val selected = MutableStateFlow<LibraryItem?>(null)
    private val section = MutableStateFlow(LibrarySection.FAVORITES)
    private val retrySignal = MutableStateFlow(0)
    private val favorites = retrySignal.flatMapLatest {
        repository.observeFavorites()
            .map< List<LibraryItem>, LibraryLoadState> { LibraryLoadState.Ready(it) }
            .onStart { emit(LibraryLoadState.Loading) }
            .catch { emit(LibraryLoadState.Error(it.message ?: "Unable to load favorites.")) }
    }
    private val recent = retrySignal.flatMapLatest {
        repository.observeRecent()
            .map<List<LibraryItem>, LibraryLoadState> { LibraryLoadState.Ready(it) }
            .onStart { emit(LibraryLoadState.Loading) }
            .catch { emit(LibraryLoadState.Error(it.message ?: "Unable to load watch history.")) }
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        favorites, recent, selected, section,
    ) { favoriteState, recentState, selectedItem, selectedSection ->
        val favoriteItems = (favoriteState as? LibraryLoadState.Ready)?.items.orEmpty()
        val recentItems = (recentState as? LibraryLoadState.Ready)?.items.orEmpty()
        val error = listOf(favoriteState, recentState).filterIsInstance<LibraryLoadState.Error>().firstOrNull()
        LibraryUiState(
            section = selectedSection,
            favorites = favoriteItems,
            recent = recentItems,
            selected = selectedItem,
            status = when {
                error != null -> LibraryStatus.ERROR
                favoriteState is LibraryLoadState.Loading || recentState is LibraryLoadState.Loading -> LibraryStatus.LOADING
                else -> LibraryStatus.READY
            },
            errorMessage = error?.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun select(item: LibraryItem) { selected.value = item }
    fun selectSection(value: LibrarySection) {
        section.value = value
        selected.value = null
    }

    fun toggleFavorite(item: LibraryItem) {
        if (section.value == LibrarySection.FAVORITES && selected.value?.key == item.key) {
            selected.value = null
        }
        viewModelScope.launch { repository.toggleFavorite(item, nowMs()) }
    }

    fun removeRecent(key: LibraryKey) {
        if (section.value == LibrarySection.RECENT && selected.value?.key == key) {
            selected.value = null
        }
        viewModelScope.launch { repository.removeRecent(key) }
    }

    fun retry() {
        selected.value = null
        retrySignal.value++
    }

    class Factory(private val repository: UserLibraryRepository) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            if (modelClass.isAssignableFrom(LibraryViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                LibraryViewModel(repository) as T
            } else {
                throw IllegalArgumentException("Unknown ViewModel class")
            }
    }

    private sealed interface LibraryLoadState {
        data object Loading : LibraryLoadState
        data class Ready(val items: List<LibraryItem>) : LibraryLoadState
        data class Error(val message: String) : LibraryLoadState
    }
}
