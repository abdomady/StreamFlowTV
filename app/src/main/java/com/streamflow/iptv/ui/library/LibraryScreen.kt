package com.streamflow.iptv.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streamflow.iptv.domain.model.LibraryItem
import com.streamflow.iptv.domain.model.LibraryItemKind
import com.streamflow.iptv.ui.image.ArtworkSizes
import com.streamflow.iptv.ui.image.StreamFlowArtwork
import com.streamflow.iptv.ui.live.EmptyInline
import com.streamflow.iptv.ui.live.Panel
import com.streamflow.iptv.ui.live.SelectableRow
import com.streamflow.iptv.ui.live.SkeletonList
import com.streamflow.iptv.ui.theme.DeviceFormFactor
import com.streamflow.iptv.ui.theme.ScreenOrientation
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowRadius
import com.streamflow.iptv.ui.theme.StreamFlowSpacing

@Composable
fun LibraryPanel(
    state: LibraryUiState,
    formFactor: DeviceFormFactor,
    orientation: ScreenOrientation = ScreenOrientation.PORTRAIT,
    modifier: Modifier = Modifier,
    onSelectSection: (LibrarySection) -> Unit,
    onSelect: (LibraryItem) -> Unit,
    onPlay: (LibraryItem) -> Unit,
    onToggleFavorite: (LibraryItem) -> Unit,
    onRemoveRecent: (com.streamflow.iptv.domain.model.LibraryKey) -> Unit,
    onRetry: () -> Unit = {},
) {
    val list = @Composable { pane: Modifier ->
        Panel(pane, "Library") {
            Row(horizontalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm)) {
                SectionButton("Favorites (${state.favorites.size})", state.section == LibrarySection.FAVORITES, formFactor) {
                    onSelectSection(LibrarySection.FAVORITES)
                }
                SectionButton("Recent (${state.recent.size})", state.section == LibrarySection.RECENT, formFactor) {
                    onSelectSection(LibrarySection.RECENT)
                }
            }
            when {
                state.status == LibraryStatus.LOADING -> SkeletonList()
                state.status == LibraryStatus.ERROR -> {
                    EmptyInline("Unable to load Library", state.errorMessage ?: "Check the connection and retry.")
                    ActionButton("Retry", true, onRetry)
                }
                state.visibleItems.isEmpty() -> {
                EmptyInline(
                    if (state.section == LibrarySection.FAVORITES) "No favorites yet" else "No recent playback",
                    "Items from Live, VOD, and Series keep separate content identities.",
                )
                }
                else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm),
                ) {
                    items(state.visibleItems, key = { item ->
                        "${item.key.contentType.storageKey}:${item.key.itemKind.storageKey}:${item.key.streamId}"
                    }) { item ->
                        LibraryItemRow(
                            item = item,
                            selected = state.selected?.key == item.key,
                            onClick = { onSelect(item) },
                            focusRequester = remember(item.key) { FocusRequester() },
                        )
                    }
                }
            }
            }
        }
    }
    val details = @Composable { pane: Modifier ->
        Panel(pane, "Selected item") {
            val item = state.selected
            if (item == null) {
                EmptyInline("No item selected", "Choose an item from Favorites or Recently Watched.")
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StreamFlowArtwork(item.imageUrl, item.title, ArtworkSizes.Detail)
                    Column(
                        modifier = Modifier.padding(start = StreamFlowSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.xs),
                    ) {
                        Text(item.title, style = MaterialTheme.typography.titleLarge, color = StreamFlowColors.TextPrimary)
                        ContentBadge(item)
                    }
                }
                Text(item.subtitle(), color = StreamFlowColors.TextSecondary)
                item.categoryId?.takeIf { it.isNotBlank() }?.let {
                    Text("Category $it", color = StreamFlowColors.TextMuted, style = MaterialTheme.typography.labelMedium)
                }
                if (item.key.itemKind != LibraryItemKind.SERIES) {
                    ActionButton("Play", true) { onPlay(item) }
                } else {
                    Text(
                        "Select a series episode from Browse to start playback.",
                        color = StreamFlowColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                ActionButton("Toggle Favorite") { onToggleFavorite(item) }
                if (state.section == LibrarySection.RECENT) {
                    ActionButton("Remove from Recently Watched") { onRemoveRecent(item.key) }
                }
            }
        }
    }
    if (orientation == ScreenOrientation.LANDSCAPE) {
        Row(modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(StreamFlowSpacing.lg)) {
            list(Modifier.weight(0.58f).fillMaxHeight())
            details(Modifier.weight(0.42f).fillMaxHeight())
        }
    } else {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.lg)) {
            list(Modifier.fillMaxWidth())
            details(Modifier.fillMaxWidth())
        }
    }
}

private fun LibraryItem.subtitle(): String = when (key.itemKind) {
    LibraryItemKind.SERIES_EPISODE ->
        "${key.contentType.storageKey} • S${season ?: 0} E${episodeNum ?: 0} • ID ${key.streamId}"
    else -> "${key.contentType.storageKey} • ID ${key.streamId}"
}

@Composable
private fun LibraryItemRow(
    item: LibraryItem,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(StreamFlowRadius.sm)
    val border = when {
        focused -> StreamFlowColors.FocusRing
        selected -> StreamFlowColors.AccentPrimary
        else -> StreamFlowColors.BorderSubtle
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .height(StreamFlowSpacing.tvRowMinHeight)
            .clip(shape)
            .background(if (focused || selected) StreamFlowColors.SurfaceElevated else StreamFlowColors.SurfaceMuted)
            .border(if (focused) 2.dp else 1.dp, border, shape)
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = StreamFlowSpacing.md, vertical = StreamFlowSpacing.sm)
            .semantics { contentDescription = "${item.key.contentType.storageKey}: ${item.title}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StreamFlowArtwork(item.imageUrl, item.title, ArtworkSizes.Row)
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = StreamFlowSpacing.md),
            verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.xs),
        ) {
            Text(item.title, color = StreamFlowColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.subtitle(), color = StreamFlowColors.TextSecondary, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
        ContentBadge(item)
    }
}

@Composable
private fun ContentBadge(item: LibraryItem) {
    AssistChip(
        onClick = {},
        enabled = false,
        label = { Text(item.key.contentType.storageKey) },
        colors = AssistChipDefaults.assistChipColors(
            disabledContainerColor = StreamFlowColors.AccentPrimaryContainer,
            disabledLabelColor = StreamFlowColors.TextPrimary,
        ),
    )
}

@Composable
private fun SectionButton(label: String, selected: Boolean, formFactor: DeviceFormFactor, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.height(if (formFactor == DeviceFormFactor.TV) StreamFlowSpacing.categoryItemMinHeight else StreamFlowSpacing.touchTargetMin),
        shape = RoundedCornerShape(StreamFlowRadius.sm),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) StreamFlowColors.AccentPrimary else StreamFlowColors.SurfaceElevated,
            contentColor = if (selected) StreamFlowColors.TextInverse else StreamFlowColors.TextPrimary,
        ),
    ) { Text(label, modifier = Modifier.padding(horizontal = StreamFlowSpacing.sm)) }
}

@Composable
private fun ActionButton(label: String, primary: Boolean = false, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(StreamFlowSpacing.touchTargetMin),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) StreamFlowColors.AccentPrimary else StreamFlowColors.SurfaceElevated,
            contentColor = if (primary) StreamFlowColors.TextInverse else StreamFlowColors.TextPrimary,
        ),
    ) { Text(label) }
}
