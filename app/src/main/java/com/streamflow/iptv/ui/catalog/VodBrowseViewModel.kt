package com.streamflow.iptv.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.streamflow.iptv.domain.repository.VodCatalogRepository
import com.streamflow.iptv.domain.service.CatalogSection
import com.streamflow.iptv.domain.service.failureMessage
import com.streamflow.iptv.domain.usecase.ObserveVodCategoriesUseCase
import com.streamflow.iptv.domain.usecase.PageVodItemsUseCase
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class VodBrowseViewModel(
    repository: VodCatalogRepository,
    private val networkLoader: CatalogNetworkLoader = CatalogNetworkLoader(CatalogSection.VOD),
) : ViewModel() {
    private val categoryError = MutableStateFlow<String?>(null)
    private val categoryLoading = MutableStateFlow(true)
    private val categoryRetry = MutableStateFlow(0)
    private val refreshing = MutableStateFlow(false)
    private val refreshMessage = MutableStateFlow<String?>(null)
    private val lastGoodCategories = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    private var searchLoadJob: Job? = null

    private val categories = categoryRetry.flatMapLatest {
        ObserveVodCategoriesUseCase(repository)()
            .map { list -> list.map { it.categoryId to it.categoryName } }
            .onStart { categoryLoading.value = true }
            .onEach {
                lastGoodCategories.value = it
                categoryLoading.value = false
            }
            .catch { error ->
                categoryError.value = error.message ?: "Unable to load VOD catalog."
                emit(lastGoodCategories.value)
            }
    }
    private val selectedCategory = MutableStateFlow<String?>(null)
    private val query = MutableStateFlow("")
    private val selected = MutableStateFlow<CatalogCard?>(null)
    private val validSelectedCategory = combine(categories, selectedCategory) { cats, category ->
        category?.takeIf { selectedId -> cats.any { it.first == selectedId } }
    }.distinctUntilChanged()
    private val validSelected = combine(categories, selected) { cats, item ->
        item?.takeIf { selectedItem -> selectedItem.categoryId.isNullOrBlank() || cats.any { it.first == selectedItem.categoryId } }
    }
    @OptIn(ExperimentalCoroutinesApi::class)
    val items: Flow<PagingData<CatalogCard>> = combine(validSelectedCategory, query) { category, text -> category to text }
        .flatMapLatest { (category, text) -> PageVodItemsUseCase(repository)(category, text).map { page ->
            page.map {
                CatalogCard(it.streamId, it.name, it.rating ?: "Movie", it.containerExtension, it.streamIcon, it.categoryId)
            }
        } }.cachedIn(viewModelScope)

    private val selectionInputs = combine(
        validSelectedCategory, query, validSelected, categoryError, categoryLoading,
    ) { category, text, item, error, loading -> VodUiInputs(category, text, item, error, loading) }
    private val refreshInputs = combine(refreshing, refreshMessage) { busy, message -> RefreshInputs(busy, message) }

    val uiState = combine(categories, selectionInputs, refreshInputs) { cats, inputs, refresh ->
        CatalogUiState(
            mode = CatalogMode.VOD,
            categories = cats,
            selectedCategoryId = inputs.category,
            query = inputs.query,
            selected = inputs.selected,
            status = when {
                inputs.error != null -> CatalogStatus.ERROR
                inputs.loading -> CatalogStatus.LOADING
                cats.isEmpty() -> CatalogStatus.EMPTY
                else -> CatalogStatus.READY
            },
            errorMessage = inputs.error,
            isRefreshing = refresh.isRefreshing,
            refreshMessage = refresh.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogUiState(CatalogMode.VOD))

    fun onCategorySelected(id: String?) {
        selected.value = null
        selectedCategory.value = id
        refreshMessage.value = null
        viewModelScope.launch { loadItems(id) }
    }

    fun onQueryChange(value: String) {
        selected.value = null
        query.value = value
        searchLoadJob?.cancel()
        searchLoadJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            if (query.value == value) loadItems(selectedCategory.value)
        }
    }

    fun onSelected(item: CatalogCard) { selected.value = item }

    fun refresh() = viewModelScope.launch {
        refreshing.value = true
        refreshMessage.value = null
        val outcome = networkLoader.refreshCategories()
        refreshMessage.value = outcome.failureMessage ?: "Categories updated."
        if (outcome.failureMessage == null) loadItems(selectedCategory.value)
        refreshing.value = false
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

    class Factory(
        private val repository: VodCatalogRepository,
        private val networkLoader: CatalogNetworkLoader = CatalogNetworkLoader(CatalogSection.VOD),
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            if (modelClass.isAssignableFrom(VodBrowseViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST") (VodBrowseViewModel(repository, networkLoader) as T)
            } else throw IllegalArgumentException("Unknown ViewModel class")
    }
}

private data class VodUiInputs(
    val category: String?,
    val query: String,
    val selected: CatalogCard?,
    val error: String?,
    val loading: Boolean,
)

private const val SEARCH_DEBOUNCE_MS = 350L
