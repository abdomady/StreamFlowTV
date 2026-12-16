package com.streamflow.iptv.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.streamflow.iptv.domain.model.LiveCategory
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.domain.repository.LiveCatalogReadRepository
import com.streamflow.iptv.domain.service.CatalogSection
import com.streamflow.iptv.domain.service.failureMessage
import com.streamflow.iptv.ui.session.CatalogNetworkLoader
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LiveBrowseViewModel(
    private val repository: LiveCatalogReadRepository,
    private val networkLoader: CatalogNetworkLoader = CatalogNetworkLoader(CatalogSection.LIVE),
) : ViewModel() {

    private val selectedCategoryId = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private val selectedChannel = MutableStateFlow<LiveChannel?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val playbackMessage = MutableStateFlow<String?>(null)
    private val refreshing = MutableStateFlow(false)
    private val refreshMessage = MutableStateFlow<String?>(null)
    private var searchLoadJob: Job? = null

    private val categoriesFlow = repository.observeCategories().distinctUntilChanged()
    private val favoriteIdsFlow = repository.observeFavoriteStreamIds()
    private val recentIdsFlow = repository.observeRecentStreamIds(limit = 20)
    private val refreshState = combine(refreshing, refreshMessage) { busy, message ->
        RefreshInputs(busy, message)
    }

    private val effectiveCategoryId = combine(
        categoriesFlow,
        selectedCategoryId,
    ) { categories, categoryId ->
        categoryId?.takeIf { id -> categories.any { it.categoryId == id } }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val channels: Flow<PagingData<LiveChannel>> = combine(
        effectiveCategoryId,
        searchQuery.map { it.trim() }.distinctUntilChanged(),
    ) { categoryId, query -> categoryId to query }
        .flatMapLatest { (categoryId, query) -> repository.pagingChannels(categoryId, query) }
        .cachedIn(viewModelScope)

    private val coreState = combine(
        categoriesFlow, effectiveCategoryId, searchQuery, selectedChannel, errorMessage,
    ) { categories, categoryId, query, selected, error ->
        CoreState(categories, categoryId, query, selected, error)
    }

    val uiState: StateFlow<LiveBrowseUiState> = combine(
        coreState, favoriteIdsFlow, recentIdsFlow, playbackMessage, refreshState,
    ) { core, favorites, recent, playback, refresh ->
        val status = when {
            core.error != null && core.categories.isEmpty() -> LiveBrowseStatus.ERROR
            core.categories.isEmpty() && core.query.isBlank() -> LiveBrowseStatus.EMPTY
            else -> LiveBrowseStatus.READY
        }
        LiveBrowseUiState(
            status = status,
            categories = core.categories,
            selectedCategoryId = core.categoryId,
            query = core.query,
            selectedChannel = core.selected,
            favoriteStreamIds = favorites,
            recentStreamIds = recent,
            errorMessage = core.error,
            playbackMessage = playback,
            isRefreshing = refresh.isRefreshing,
            refreshMessage = refresh.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiveBrowseUiState())

    fun onCategorySelected(categoryId: String?) {
        val category = categoryId?.takeIf { it.isNotBlank() }
        selectedCategoryId.value = category
        viewModelScope.launch { loadItems(category) }
    }

    fun onQueryChange(value: String) {
        searchQuery.value = value
        searchLoadJob?.cancel()
        searchLoadJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            if (searchQuery.value == value) loadItems(selectedCategoryId.value)
        }
    }

    fun refresh() = viewModelScope.launch {
        refreshing.value = true
        refreshMessage.value = null
        val outcome = networkLoader.refreshCategories()
        refreshMessage.value = outcome.failureMessage ?: "Categories updated."
        if (outcome.failureMessage == null) loadItems(selectedCategoryId.value)
        refreshing.value = false
    }

    fun onChannelSelected(channel: LiveChannel) {
        selectedChannel.value = channel
    }

    fun onPlayRequested(channel: LiveChannel) {
        selectedChannel.value = channel
        playbackMessage.value = "Play requested: ${channel.name}. Player screen wiring comes in the next slice."
    }

    fun clearPlaybackMessage() { playbackMessage.value = null }

    fun reportError(message: String?) { errorMessage.value = message }

    private suspend fun loadItems(categoryId: String?) {
        val outcome = networkLoader.loadCategoryItems(categoryId)
        outcome.failureMessage?.let { refreshMessage.value = it }
    }

    override fun onCleared() {
        searchLoadJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val repository: LiveCatalogReadRepository,
        private val networkLoader: CatalogNetworkLoader = CatalogNetworkLoader(CatalogSection.LIVE),
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(LiveBrowseViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return LiveBrowseViewModel(repository, networkLoader) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 350L
    }
}

private data class CoreState(
    val categories: List<LiveCategory>,
    val categoryId: String?,
    val query: String,
    val selected: LiveChannel?,
    val error: String?,
)

private data class RefreshInputs(
    val isRefreshing: Boolean,
    val message: String?,
)
