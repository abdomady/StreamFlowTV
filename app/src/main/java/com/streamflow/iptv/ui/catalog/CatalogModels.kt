package com.streamflow.iptv.ui.catalog

import com.streamflow.iptv.domain.model.SeriesEpisode

enum class CatalogMode(val label: String) { VOD("VOD"), SERIES("Series") }

data class CatalogCard(
    val id: Int,
    val title: String,
    val subtitle: String,
    val extension: String?,
    val imageUrl: String? = null,
    val categoryId: String? = null,
)

enum class CatalogStatus { LOADING, READY, EMPTY, ERROR }

enum class EpisodeStatus { IDLE, LOADING, READY, EMPTY, ERROR }

internal data class RefreshInputs(
    val isRefreshing: Boolean,
    val message: String?,
)

data class CatalogUiState(
    val mode: CatalogMode,
    val status: CatalogStatus = CatalogStatus.LOADING,
    val categories: List<Pair<String, String>> = emptyList(),
    val selectedCategoryId: String? = null,
    val query: String = "",
    val selected: CatalogCard? = null,
    val episodes: List<SeriesEpisode> = emptyList(),
    val selectedSeason: Int? = null,
    val episodeStatus: EpisodeStatus = EpisodeStatus.IDLE,
    val episodeErrorMessage: String? = null,
    val errorMessage: String? = null,
    val isRefreshing: Boolean = false,
    val refreshMessage: String? = null,
) {
    val seasons: List<Int>
        get() = episodes.map { it.season }.distinct().sorted()

    val visibleEpisodes: List<SeriesEpisode>
        get() {
            val season = selectedSeason ?: seasons.firstOrNull() ?: return emptyList()
            return episodes.filter { it.season == season }
        }
}
