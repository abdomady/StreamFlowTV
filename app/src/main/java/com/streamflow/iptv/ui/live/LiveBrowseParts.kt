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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.streamflow.iptv.domain.model.LiveCategory
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.ui.theme.DeviceFormFactor
import com.streamflow.iptv.ui.theme.ScreenOrientation
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowRadius
import com.streamflow.iptv.ui.theme.StreamFlowSpacing
import com.streamflow.iptv.ui.theme.StreamStatusKind
import com.streamflow.iptv.ui.theme.adaptiveHorizontalSpacing

@Composable
fun HeaderBlock(
    state: LiveBrowseUiState,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("StreamFlow TV", style = MaterialTheme.typography.headlineMedium, color = StreamFlowColors.TextPrimary)
                Text("Live TV browse", style = MaterialTheme.typography.bodyMedium, color = StreamFlowColors.TextSecondary)
            }
            StatusBadge(kind = if (state.errorMessage != null) StreamStatusKind.ERROR else StreamStatusKind.LIVE)
        }
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Search channels") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = StreamFlowColors.FocusRing,
                unfocusedBorderColor = StreamFlowColors.BorderSubtle,
                focusedContainerColor = StreamFlowColors.SurfaceMuted,
                unfocusedContainerColor = StreamFlowColors.SurfaceMuted,
                focusedTextColor = StreamFlowColors.TextPrimary,
                unfocusedTextColor = StreamFlowColors.TextPrimary,
                unfocusedLabelColor = StreamFlowColors.TextSecondary,
                focusedLabelColor = StreamFlowColors.AccentPrimary,
                cursorColor = StreamFlowColors.AccentPrimary,
            ),
        )
        state.playbackMessage?.let { Text(it, color = StreamFlowColors.AccentPrimary, style = MaterialTheme.typography.labelLarge) }
        if (state.isRefreshing) {
            Text("Updating cached catalog...", color = StreamFlowColors.Buffering, style = MaterialTheme.typography.labelMedium)
        }
        state.refreshMessage?.let {
            Text(it, color = StreamFlowColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
        }
        if (state.errorMessage != null && state.status == LiveBrowseStatus.READY) {
            InlineError(message = state.errorMessage, onRetry = onRetry)
        }
    }
}

@Composable
fun BrowseContent(
    state: LiveBrowseUiState,
    channels: LazyPagingItems<LiveChannel>,
    formFactor: DeviceFormFactor,
    orientation: ScreenOrientation,
    initialFocus: FocusRequester,
    onCategorySelected: (String?) -> Unit,
    onChannelSelected: (LiveChannel) -> Unit,
    onPlay: (LiveChannel) -> Unit,
    onRetry: () -> Unit,
) {
    val gap = adaptiveHorizontalSpacing(formFactor)
    when {
        orientation == ScreenOrientation.LANDSCAPE -> {
            val categoryWidth = if (formFactor == DeviceFormFactor.TV) 320.dp else 260.dp
            val detailsWidth = if (formFactor == DeviceFormFactor.TV) 320.dp else 280.dp
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                CategoryPanel(state, Modifier.width(categoryWidth).fillMaxHeight(), initialFocus, onCategorySelected)
                ChannelPanel(state, channels, Modifier.weight(1f).fillMaxHeight(), formFactor, onChannelSelected, onPlay, onRetry)
                DetailsPanel(state.selectedChannel, Modifier.width(detailsWidth).fillMaxHeight(), onPlay)
            }
        }
        formFactor == DeviceFormFactor.MOBILE -> {
            Column(verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.lg), modifier = Modifier.fillMaxSize()) {
                CategoryPanel(state, Modifier.fillMaxWidth().height(220.dp), initialFocus, onCategorySelected)
                ChannelPanel(state, channels, Modifier.weight(1f).fillMaxWidth(), formFactor, onChannelSelected, onPlay, onRetry)
                DetailsPanel(state.selectedChannel, Modifier.fillMaxWidth(), onPlay)
            }
        }
        else -> {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                CategoryPanel(state, Modifier.width(320.dp).fillMaxHeight(), initialFocus, onCategorySelected)
                ChannelPanel(state, channels, Modifier.weight(1f).fillMaxHeight(), formFactor, onChannelSelected, onPlay, onRetry)
                DetailsPanel(state.selectedChannel, Modifier.width(320.dp).fillMaxHeight(), onPlay)
            }
        }
    }
}
