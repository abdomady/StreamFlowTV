package com.streamflow.iptv.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.domain.repository.SeriesCatalogRepository
import com.streamflow.iptv.domain.service.CatalogSection
import com.streamflow.iptv.domain.service.failureMessage
import com.streamflow.iptv.domain.usecase.ObserveSeriesCategoriesUseCase
import com.streamflow.iptv.domain.usecase.ObserveSeriesEpisodesUseCase
import com.streamflow.iptv.domain.usecase.PageSeriesItemsUseCase
import com.streamflow.iptv.ui.session.CatalogNetworkLoader
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SeriesBrowseViewModel(
    repository: SeriesCatalogRepository,
    private val networkLoader: CatalogNetworkLoader = CatalogNetworkLoader(CatalogSection.SERIES),
) : ViewModel() {
    private val categoryError = MutableStateFlow<String?>(null)
    private val categoryLoading = MutableStateFlow(true)
    private val categoryRetry = MutableStateFlow(0)
    private val refreshing = MutableStateFlow(false)
    private val refreshMessage = MutableStateFlow<String?>(null)
    private val lastGoodCategories = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    private var searchLoadJob: Job? = null

    private val categories = categoryRetry.flatMapLatest {
        ObserveSeriesCategoriesUseCase(repository)()
            .map { list -> list.map { it.categoryId to it.categoryName } }
            .onStart { categoryLoading.value = true }
            .onEach {
                lastGoodCategories.value = it
                categoryLoading.value = false
            }
            .catch { error ->
                categoryError.value = error.message ?: "Unable to load Series catalog."
                emit(lastGoodCategories.value)
            }
    }
    private val selectedCategory = MutableStateFlow<String?>(null)
    private val query = MutableStateFlow("")
    private val selected = MutableStateFlow<CatalogCard?>(null)
    private val selectedSeriesId = MutableStateFlow<Int?>(null)
    private val selectedSeason = MutableStateFlow<Int?>(null)
    private val episodeRetry = MutableStateFlow(0)
    private val validSelectedCategory = combine(categories, selectedCategory) { cats, category ->
        category?.takeIf { selectedId -> cats.any { it.first == selectedId } }
    }.distinctUntilChanged()
    private val validSelected = combine(categories, selected) { cats, item ->
        item?.takeIf { selectedItem -> selectedItem.categoryId.isNullOrBlank() || cats.any { it.first == selectedItem.categoryId } }
    }
    @OptIn(ExperimentalCoroutinesApi::class)
    val items: Flow<PagingData<CatalogCard>> = combine(validSelectedCategory, query) { category, text -> category to text }
        .flatMapLatest { (category, text) -> PageSeriesItemsUseCase(repository)(category, text).map { page ->
            page.map { CatalogCard(it.seriesId, it.name, it.rating ?: "Series", null, it.cover, it.categoryId) }
        } }.cachedIn(viewModelScope)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val episodes: Flow<EpisodeUiState> = combine(selectedSeriesId, episodeRetry) { id, _ -> id }
        .flatMapLatest { id ->
            if (id == null) {
                flowOf(EpisodeUiState())
            } else {
                ObserveSeriesEpisodesUseCase(repository)(id)
                    .map { list ->
                        EpisodeUiState(
                            episodes = list,
                            status = if (list.isEmpty()) EpisodeStatus.EMPTY else EpisodeStatus.READY,
                        )
                    }
                    .onStart { emit(EpisodeUiState(status = EpisodeStatus.LOADING)) }
                    .catch { error ->
                        emit(EpisodeUiState(EpisodeStatus.ERROR, error.message ?: "Unable to load episodes."))
                    }
            }
        }
    private val seriesSelectionInputs = combine(
        categories, validSelectedCategory, query, validSelected,
    ) { cats, category, text, item -> SeriesSelectionInputs(cats, category, text, item) }
    private val seriesUiInputs = combine(
        seriesSelectionInputs,
        combine(selectedSeason, episodes) { season, episodeState -> season to episodeState },
    ) { selection, episodeInputs ->
        SeriesUiInputs(
            selection.categories,
            selection.category,
            selection.query,
            selection.selected,
            episodeInputs.first,
            episodeInputs.second,
        )
    }
    private val refreshInputs = combine(refreshing, refreshMessage) { busy, message -> RefreshInputs(busy, message) }

    val uiState = combine(seriesUiInputs, categoryError, categoryLoading, refreshInputs) { inputs, error, loading, refresh ->
        val episodeState = inputs.episodeState
        CatalogUiState(
            mode = CatalogMode.SERIES,
            categories = inputs.categories,
            selectedCategoryId = inputs.category,
            query = inputs.query,
            selected = inputs.selected,
            episodes = episodeState.episodes,
            selectedSeason = inputs.season?.takeIf { it in episodeState.episodes.map { episode -> episode.season } },
            episodeStatus = episodeState.status,
            episodeErrorMessage = episodeState.errorMessage,
            status = when {
                error != null -> CatalogStatus.ERROR
                loading -> CatalogStatus.LOADING
                inputs.categories.isEmpty() -> CatalogStatus.EMPTY
                else -> CatalogStatus.READY
            },
            errorMessage = error,
            isRefreshing = refresh.isRefreshing,
            refreshMessage = refresh.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogUiState(CatalogMode.SERIES))

    fun onCategorySelected(id: String?) {
        selected.value = null
        selectedSeriesId.value = null
        selectedSeason.value = null
        selectedCategory.value = id
        refreshMessage.value = null
        viewModelScope.launch { loadItems(id) }
    }

    fun onQueryChange(value: String) {
        selected.value = null
        selectedSeriesId.value = null
        selectedSeason.value = null
        query.value = value
        searchLoadJob?.cancel()
        searchLoadJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            if (query.value == value) loadItems(selectedCategory.value)
        }
    }

    fun onSelected(item: CatalogCard) {
        selected.value = item
        selectedSeriesId.value = item.id
        selectedSeason.value = null
        loadEpisodes(item.id)
    }

    fun onSeasonSelected(season: Int) { selectedSeason.value = season }

    fun refresh() = viewModelScope.launch {
        refreshing.value = true
        refreshMessage.value = null
        val outcome = networkLoader.refreshCategories()
        refreshMessage.value = outcome.failureMessage ?: "Categories updated."
        if (outcome.failureMessage == null) loadItems(selectedCategory.value)
        refreshing.value = false
    }

    fun retryEpisodes() {
        episodeRetry.value++
        selectedSeriesId.value?.let(::loadEpisodes)
    }

    fun retry() {
        categoryError.value = null
        categoryLoading.value = true
        categoryRetry.value++
        refresh()
    }

    override fun onCleared() {
        searchLoadJob?.cancel()
        super.onCleared()
    }

    private suspend fun loadItems(categoryId: String?) {
        val outcome = networkLoader.loadCategoryItems(categoryId)
        outcome.failureMessage?.let { refreshMessage.value = it }
    }

    private fun loadEpisodes(seriesId: Int) = viewModelScope.launch {
        val outcome = networkLoader.loadSeriesEpisodes(seriesId)
        outcome.failureMessage?.let { refreshMessage.value = it }
    }

    class Factory(
        private val repository: SeriesCatalogRepository,
        private val networkLoader: CatalogNetworkLoader = CatalogNetworkLoader(CatalogSection.SERIES),
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            if (modelClass.isAssignableFrom(SeriesBrowseViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST") (SeriesBrowseViewModel(repository, networkLoader) as T)
            } else throw IllegalArgumentException("Unknown ViewModel class")
    }
}

private data class SeriesUiInputs(
    val categories: List<Pair<String, String>>,
    val category: String?,
    val query: String,
    val selected: CatalogCard?,
    val season: Int?,
    val episodeState: EpisodeUiState,
)

private data class SeriesSelectionInputs(
    val categories: List<Pair<String, String>>,
    val category: String?,
    val query: String,
    val selected: CatalogCard?,
)

private data class EpisodeUiState(
    val status: EpisodeStatus = EpisodeStatus.IDLE,
    val errorMessage: String? = null,
    val episodes: List<SeriesEpisode> = emptyList(),
)

private const val SEARCH_DEBOUNCE_MS = 350L
