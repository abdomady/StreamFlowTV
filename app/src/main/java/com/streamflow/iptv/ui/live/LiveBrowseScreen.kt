package com.streamflow.iptv.ui.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.paging.compose.LazyPagingItems
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.ui.theme.DeviceFormFactor
import com.streamflow.iptv.ui.theme.ScreenOrientation
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowSpacing
import com.streamflow.iptv.ui.theme.rememberDeviceFormFactor
import com.streamflow.iptv.ui.theme.rememberScreenOrientation
import com.streamflow.iptv.ui.theme.rememberScreenPadding

@Composable
fun LiveBrowseRoute(
    state: LiveBrowseUiState,
    channels: LazyPagingItems<LiveChannel>,
    onCategorySelected: (String?) -> Unit,
    onQueryChange: (String) -> Unit,
    onChannelSelected: (LiveChannel) -> Unit,
    onPlay: (LiveChannel) -> Unit,
    onRetry: () -> Unit,
) {
    LiveBrowseScreen(
        state = state,
        channels = channels,
        formFactor = rememberDeviceFormFactor(),
        orientation = rememberScreenOrientation(),
        onCategorySelected = onCategorySelected,
        onQueryChange = onQueryChange,
        onChannelSelected = onChannelSelected,
        onPlay = onPlay,
        onRetry = onRetry,
    )
}

@Composable
fun LiveBrowseScreen(
    state: LiveBrowseUiState,
    channels: LazyPagingItems<LiveChannel>,
    formFactor: DeviceFormFactor,
    orientation: ScreenOrientation = ScreenOrientation.PORTRAIT,
    onCategorySelected: (String?) -> Unit,
    onQueryChange: (String) -> Unit,
    onChannelSelected: (LiveChannel) -> Unit,
    onPlay: (LiveChannel) -> Unit,
    onRetry: () -> Unit,
) {
    val initialFocus = remember { FocusRequester() }
    var didRequestInitialFocus by remember { mutableStateOf(false) }
    val padding = rememberScreenPadding(formFactor)
    LaunchedEffect(state.status, state.categories.isNotEmpty(), state.errorMessage) {
        if (!didRequestInitialFocus && state.status != LiveBrowseStatus.LOADING) {
            didRequestInitialFocus = runCatching { initialFocus.requestFocus() }.isSuccess
        }
    }
    Surface(modifier = Modifier.fillMaxSize(), color = StreamFlowColors.Canvas) {
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(
                if (orientation == ScreenOrientation.LANDSCAPE) StreamFlowSpacing.md else StreamFlowSpacing.lg,
            ),
        ) {
            HeaderBlock(state = state, onQueryChange = onQueryChange, onRetry = onRetry)
            when (state.status) {
                LiveBrowseStatus.LOADING -> LoadingState(formFactor)
                LiveBrowseStatus.ERROR -> ErrorState(state.errorMessage, onRetry, initialFocus)
                LiveBrowseStatus.EMPTY -> EmptyState(onRetry, initialFocus)
                LiveBrowseStatus.READY -> BrowseContent(
                    state = state,
                    channels = channels,
                    formFactor = formFactor,
                    orientation = orientation,
                    initialFocus = initialFocus,
                    onCategorySelected = onCategorySelected,
                    onChannelSelected = onChannelSelected,
                    onPlay = onPlay,
                    onRetry = onRetry,
                )
            }
        }
    }
}
