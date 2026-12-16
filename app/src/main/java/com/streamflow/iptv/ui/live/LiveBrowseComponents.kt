package com.streamflow.iptv.ui.live

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.streamflow.iptv.domain.model.LiveCategory
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.ui.theme.DeviceFormFactor
import com.streamflow.iptv.ui.theme.LtrContent
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowRadius
import com.streamflow.iptv.ui.theme.StreamFlowSpacing
import com.streamflow.iptv.ui.theme.StreamStatusKind

@Composable
fun CategoryPanel(
    state: LiveBrowseUiState,
    modifier: Modifier,
    initialFocus: FocusRequester,
    onCategorySelected: (String?) -> Unit,
) {
    Panel(modifier = modifier, title = "Categories") {
        Text(
            "Groups",
            color = StreamFlowColors.TextSecondary,
            style = MaterialTheme.typography.labelLarge,
        )
        if (state.categories.isEmpty()) {
            EmptyInline("No categories yet", "Sync a playlist to load categories.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm)) {
                item(key = "all-channels") {
                    val selected = state.selectedCategoryId == null
                    SelectableRow(
                        title = "All channels",
                        subtitle = "Show every live channel",
                        selected = selected,
                        onClick = { onCategorySelected(null) },
                        focusRequester = if (selected) initialFocus else remember { FocusRequester() },
                        minHeight = StreamFlowSpacing.categoryItemMinHeight,
                    )
                }
                items(state.categories, key = { it.categoryId }) { category ->
                    val selected = category.categoryId == state.selectedCategoryId
                    val isFirst = category.categoryId == state.categories.firstOrNull()?.categoryId
                    val requester = when {
                        selected -> initialFocus
                        state.selectedCategoryId == null && isFirst -> remember { FocusRequester() }
                        else -> remember(category.categoryId) { FocusRequester() }
                    }
                    SelectableRow(
                        title = category.categoryName,
                        subtitle = "Category ID ${category.categoryId}",
                        selected = selected,
                        onClick = { onCategorySelected(category.categoryId) },
                        focusRequester = requester,
                        minHeight = StreamFlowSpacing.categoryItemMinHeight,
                    )
                }
            }
        }
    }
}

@Composable
fun ChannelPanel(
    state: LiveBrowseUiState,
    channels: LazyPagingItems<LiveChannel>,
    modifier: Modifier,
    formFactor: DeviceFormFactor,
    onChannelSelected: (LiveChannel) -> Unit,
    onPlay: (LiveChannel) -> Unit,
    onRetry: () -> Unit,
) {
    val selectedCategory = state.categories.firstOrNull { it.categoryId == state.selectedCategoryId }?.categoryName
    val groupLabel = selectedCategory ?: "All channels"
    val count = channels.itemCount
    Panel(modifier = modifier, title = "Channels") {
        Text(
            "$groupLabel • $count items",
            color = StreamFlowColors.TextSecondary,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val refresh = channels.loadState.refresh
        when {
            refresh is LoadState.Loading && channels.itemCount == 0 -> SkeletonList()
            refresh is LoadState.Error && channels.itemCount == 0 ->
                ErrorInline("Unable to load channels.", onRetry)
            channels.itemCount == 0 -> EmptyInline("No channels found", "Try another group or search.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm), modifier = Modifier.fillMaxSize()) {
                items(channels.itemCount, key = { index -> channels[index]?.streamId ?: index }) { index ->
                    val channel = channels[index] ?: return@items
                    ChannelRow(
                        channel = channel,
                        selected = state.selectedChannel?.streamId == channel.streamId,
                        isFavorite = channel.streamId in state.favoriteStreamIds,
                        isRecent = channel.streamId in state.recentStreamIds,
                        formFactor = formFactor,
                        onSelect = { onChannelSelected(channel) },
                        onPlay = { onPlay(channel) },
                    )
                }
                if (channels.loadState.append is LoadState.Loading) {
                    item { LoadingInline("Loading more channels...") }
                }
                if (channels.loadState.append is LoadState.Error) {
                    item { ErrorInline("Could not load more channels.", onRetry) }
                }
            }
        }
    }
}

@Composable
fun DetailsPanel(selected: LiveChannel?, modifier: Modifier, onPlay: (LiveChannel) -> Unit) {
    Panel(modifier = modifier, title = "Now selected") {
        if (selected == null) {
            EmptyInline("No channel selected", "Choose a channel to see details and play.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.md)) {
                Text(selected.name, style = MaterialTheme.typography.titleLarge, color = StreamFlowColors.TextPrimary)
                Text("Stream #${selected.streamId}", style = MaterialTheme.typography.bodyMedium, color = StreamFlowColors.TextSecondary)
                selected.epgChannelId?.takeIf { it.isNotBlank() }?.let {
                    Text("EPG: $it", style = MaterialTheme.typography.bodyMedium, color = StreamFlowColors.TextSecondary)
                }
                LtrContent {
                    Text("Time format: 00:00 / 00:00", style = MaterialTheme.typography.labelLarge, color = StreamFlowColors.TextMuted)
                }
                Button(
                    onClick = { onPlay(selected) },
                    colors = ButtonDefaults.buttonColors(containerColor = StreamFlowColors.AccentPrimary, contentColor = StreamFlowColors.TextInverse),
                    modifier = Modifier.fillMaxWidth().height(StreamFlowSpacing.touchTargetMin),
                ) { Text("Play channel") }
            }
        }
    }
}
