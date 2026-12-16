package com.streamflow.iptv.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.ui.image.ArtworkSizes
import com.streamflow.iptv.ui.image.StreamFlowArtwork
import com.streamflow.iptv.ui.live.EmptyInline
import com.streamflow.iptv.ui.live.Panel
import com.streamflow.iptv.ui.live.SkeletonList
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowRadius
import com.streamflow.iptv.ui.theme.StreamFlowSpacing

@Composable
fun CatalogBrowseScreen(
    state: CatalogUiState,
    items: LazyPagingItems<CatalogCard>,
    modifier: Modifier = Modifier,
    onCategory: (String?) -> Unit,
    onQuery: (String) -> Unit,
    onSelect: (CatalogCard) -> Unit,
    onPlay: (CatalogCard) -> Unit,
    onFavorite: (CatalogCard) -> Unit,
    onEpisode: (SeriesEpisode) -> Unit,
    onSeason: (Int) -> Unit = {},
    onRetry: () -> Unit,
    onRetryEpisodes: () -> Unit = onRetry,
    isFavorite: (CatalogCard) -> Boolean = { false },
    isTv: Boolean = false,
) {
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.md)) {
        Text("${state.mode.label} catalog", color = StreamFlowColors.TextPrimary)
        if (state.isRefreshing) {
            Text("Updating cached catalog...", color = StreamFlowColors.Buffering, style = MaterialTheme.typography.labelMedium)
        }
        state.refreshMessage?.let {
            Text(it, color = StreamFlowColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
        }
        OutlinedTextField(
            value = state.query,
            onValueChange = onQuery,
            label = { Text("Search ${state.mode.label}") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        CategoryRail(state, onCategory, isTv)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth < 720.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.md)) {
                    Panel(Modifier.fillMaxWidth().weight(0.55f), "Titles") {
                        CatalogList(state, items, onSelect, onRetry)
                    }
                    Panel(Modifier.fillMaxWidth().weight(0.45f), "Selected") {
                        SelectedCatalogItem(state, onPlay, onFavorite, onEpisode, onSeason, onRetryEpisodes, isFavorite)
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(StreamFlowSpacing.md)) {
                    Panel(Modifier.weight(1f).fillMaxSize(), "Titles") {
                        CatalogList(state, items, onSelect, onRetry)
                    }
                    Panel(Modifier.weight(1f).fillMaxSize(), "Selected") {
                        SelectedCatalogItem(state, onPlay, onFavorite, onEpisode, onSeason, onRetryEpisodes, isFavorite)
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryRail(state: CatalogUiState, onCategory: (String?) -> Unit, isTv: Boolean) {
    val firstCategoryFocus = remember { FocusRequester() }
    LaunchedEffect(isTv) {
        if (isTv) runCatching { firstCategoryFocus.requestFocus() }
    }
    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm)) {
        item {
            CategoryButton(
                "All",
                state.selectedCategoryId == null,
                Modifier.focusRequester(firstCategoryFocus),
            ) { onCategory(null) }
        }
        state.categories.forEach { (id, name) ->
            item { CategoryButton(name, state.selectedCategoryId == id) { onCategory(id) } }
        }
    }
}

@Composable
private fun CategoryButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(StreamFlowSpacing.touchTargetMin),
        shape = RoundedCornerShape(StreamFlowRadius.sm),
    ) { Text(if (selected) "✓ $label" else label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun CatalogList(
    state: CatalogUiState,
    items: LazyPagingItems<CatalogCard>,
    onSelect: (CatalogCard) -> Unit,
    onRetry: () -> Unit,
) {
    when {
        state.status == CatalogStatus.ERROR || (items.loadState.refresh is LoadState.Error && items.itemCount == 0) -> {
            EmptyInline("Unable to load ${state.mode.label}", state.errorMessage ?: "Check the connection and retry.")
            Button(onClick = onRetry) { Text("Retry") }
        }
        items.loadState.refresh is LoadState.Loading -> SkeletonList()
        state.status == CatalogStatus.EMPTY || items.itemCount == 0 -> {
            EmptyInline(
                if (state.query.isBlank()) "No ${state.mode.label} titles" else "No matching ${state.mode.label} titles",
                "Try another search or sync the catalog from Server.",
            )
            Button(onClick = onRetry) { Text("Retry") }
        }
        else -> {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm)) {
                if (items.loadState.refresh is LoadState.Error) {
                    item {
                        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                            Text("Refresh failed — retry")
                        }
                    }
                }
                items(items.itemCount) { index -> items[index]?.let { CatalogItemRow(it, onSelect) } }
                if (items.loadState.append is LoadState.Loading) item { SkeletonList() }
                if (items.loadState.append is LoadState.Error) {
                    item {
                        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Retry more") }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogItemRow(item: CatalogCard, onSelect: (CatalogCard) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(StreamFlowRadius.sm)
    Row(
        modifier = Modifier.fillMaxWidth().height(StreamFlowSpacing.tvRowMinHeight)
            .clip(shape)
            .background(if (focused) StreamFlowColors.SurfaceElevated else StreamFlowColors.SurfaceMuted)
            .border(if (focused) 2.dp else 1.dp, if (focused) StreamFlowColors.FocusRing else StreamFlowColors.BorderSubtle, shape)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable { onSelect(item) }
            .padding(StreamFlowSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StreamFlowArtwork(imageUrl = item.imageUrl, title = item.title, size = ArtworkSizes.Compact)
        Column(Modifier.padding(start = StreamFlowSpacing.md)) {
            Text(item.title, color = StreamFlowColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.subtitle, color = StreamFlowColors.TextSecondary, style = androidx.compose.material3.MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun SelectedCatalogItem(
    state: CatalogUiState,
    onPlay: (CatalogCard) -> Unit,
    onFavorite: (CatalogCard) -> Unit,
    onEpisode: (SeriesEpisode) -> Unit,
    onSeason: (Int) -> Unit,
    onRetryEpisodes: () -> Unit,
    isFavorite: (CatalogCard) -> Boolean,
) {
    val item = state.selected
    if (item == null) {
        EmptyInline("Nothing selected", "Choose a title to see details and actions.")
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm)) {
        Text(item.title, color = StreamFlowColors.TextPrimary)
        Text(item.subtitle, color = StreamFlowColors.TextSecondary)
        when (state.mode) {
            CatalogMode.VOD -> Button(onClick = { onPlay(item) }, modifier = Modifier.fillMaxWidth()) { Text("Play movie") }
            CatalogMode.SERIES -> {
                when (state.episodeStatus) {
                    EpisodeStatus.IDLE, EpisodeStatus.LOADING -> Text("Loading episodes…", color = StreamFlowColors.TextSecondary)
                    EpisodeStatus.ERROR -> {
                        EmptyInline("Unable to load episodes", state.episodeErrorMessage ?: "Retry episode loading.")
                        Button(onClick = onRetryEpisodes) { Text("Retry episodes") }
                    }
                    EpisodeStatus.EMPTY -> EmptyInline(
                        "No episodes available",
                        "Select another series or sync the catalog again.",
                    )
                    EpisodeStatus.READY -> {
                        SeasonRail(state, onSeason)
                        Text("Choose an episode", color = StreamFlowColors.TextPrimary)
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                            verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm),
                        ) {
                            items(state.visibleEpisodes, key = { it.episodeId }) { episode ->
                                Button(onClick = { onEpisode(episode) }, modifier = Modifier.fillMaxWidth()) {
                                    Text("S${episode.season} E${episode.episodeNum}  ${episode.title}")
                                }
                            }
                        }
                    }
                }
            }
        }
        Button(onClick = { onFavorite(item) }, modifier = Modifier.fillMaxWidth()) {
            Text(if (isFavorite(item)) "Remove from Favorites" else "Add to Favorites")
        }
    }
}

@Composable
private fun SeasonRail(state: CatalogUiState, onSeason: (Int) -> Unit) {
    val activeSeason = state.selectedSeason ?: state.seasons.firstOrNull()
    LazyRow(horizontalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm)) {
        items(state.seasons) { season ->
            Button(
                onClick = { onSeason(season) },
                modifier = Modifier.height(StreamFlowSpacing.touchTargetMin),
            ) {
                Text(if (season == activeSeason) "✓ Season $season" else "Season $season")
            }
        }
    }
}
