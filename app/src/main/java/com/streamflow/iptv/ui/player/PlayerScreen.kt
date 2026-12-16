package com.streamflow.iptv.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.player.StreamFlowPlayerSession
import com.streamflow.iptv.ui.live.StatusBadge
import com.streamflow.iptv.ui.theme.DeviceFormFactor
import com.streamflow.iptv.ui.theme.LtrContent
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowRadius
import com.streamflow.iptv.ui.theme.StreamFlowSpacing
import com.streamflow.iptv.ui.theme.StreamStatusKind
import com.streamflow.iptv.ui.theme.rememberScreenPadding

@Composable
fun PlayerScreen(
    state: PlayerUiState,
    session: StreamFlowPlayerSession,
    formFactor: DeviceFormFactor,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onRetry: () -> Unit,
    onToggleFormat: () -> Unit,
) {
    val playFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    var didFocus by remember(state.selectedChannel?.streamId) { mutableStateOf(false) }
    LaunchedEffect(state.selectedChannel?.streamId, state.errorMessage != null) {
        if (!didFocus) {
            val target = if (state.errorMessage != null) retryFocus else playFocus
            didFocus = runCatching { target.requestFocus() }.isSuccess
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StreamFlowColors.Canvas)
            .padding(rememberScreenPadding(formFactor)),
        verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.md),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(state.selectedTitle ?: state.selectedChannel?.name ?: "Player", style = MaterialTheme.typography.headlineMedium, color = StreamFlowColors.TextPrimary)
                Text(
                    "${state.playbackKind.name.replace('_', ' ')} • format ${state.liveFormat.extension.uppercase()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StreamFlowColors.TextSecondary,
                )
            }
            val badge = when {
                state.errorMessage != null -> StreamStatusKind.ERROR
                state.isBuffering -> StreamStatusKind.BUFFERING
                state.isPlaying -> StreamStatusKind.LIVE
                else -> StreamStatusKind.NEUTRAL
            }
            StatusBadge(kind = badge)
        }

        LtrContent {
            PlayerSurface(session = session, modifier = Modifier.fillMaxWidth().weight(1f))
        }

        LtrContent {
            SeekBarReadout(positionMs = state.positionMs, durationMs = state.durationMs, modifier = Modifier.fillMaxWidth())
        }

        state.errorMessage?.let {
            Text(it, color = StreamFlowColors.Error, style = MaterialTheme.typography.bodyMedium)
        }
        state.userMessage?.let {
            Text(it, color = StreamFlowColors.AccentPrimary, style = MaterialTheme.typography.bodyMedium)
        }

        ControlsRow(
            isPlaying = state.isPlaying,
            hasError = state.errorMessage != null,
            playFocusRequester = playFocus,
            retryFocusRequester = retryFocus,
            onBack = onBack,
            onPlayPause = onPlayPause,
            onSeekBack = onSeekBack,
            onSeekForward = onSeekForward,
            onRetry = onRetry,
            onToggleFormat = onToggleFormat,
        )

        if (formFactor == DeviceFormFactor.TV) {
            Text("D-Pad: left/right seek, OK toggles play/pause. Back returns to browse.", color = StreamFlowColors.TextMuted, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun PlayerSurface(session: StreamFlowPlayerSession, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val playerView = remember {
        PlayerView(context).apply {
            useController = false
            setShutterBackgroundColor(android.graphics.Color.BLACK)
        }
    }
    DisposableEffect(session, playerView) {
        playerView.player = session.player
        onDispose {
            if (playerView.player === session.player) {
                playerView.player = null
            }
        }
    }
    Box(
        modifier = modifier
            .border(1.dp, StreamFlowColors.BorderStrong, RoundedCornerShape(StreamFlowRadius.md))
            .background(Color.Black, RoundedCornerShape(StreamFlowRadius.md)),
    ) {
        AndroidView(factory = { playerView }, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun SeekBarReadout(positionMs: Long, durationMs: Long, modifier: Modifier = Modifier) {
    val safeDuration = durationMs.coerceAtLeast(0L)
    val safePosition = positionMs.coerceIn(0L, if (safeDuration > 0) safeDuration else Long.MAX_VALUE)
    val progress = if (safeDuration > 0) safePosition.toFloat() / safeDuration.toFloat() else 0f
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.xs)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(StreamFlowColors.SurfaceMuted, RoundedCornerShape(StreamFlowRadius.pill))
                .border(1.dp, StreamFlowColors.BorderSubtle, RoundedCornerShape(StreamFlowRadius.pill))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(8.dp)
                    .background(StreamFlowColors.AccentPrimary, RoundedCornerShape(StreamFlowRadius.pill))
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = formatMs(safePosition),
                color = StreamFlowColors.TextSecondary,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", fontFamily = FontFamily.Monospace),
            )
            Text(
                text = if (safeDuration > 0) formatMs(safeDuration) else "LIVE",
                color = StreamFlowColors.TextSecondary,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", fontFamily = FontFamily.Monospace),
            )
        }
    }
}

@Composable
private fun ControlsRow(
    isPlaying: Boolean,
    hasError: Boolean,
    playFocusRequester: FocusRequester,
    retryFocusRequester: FocusRequester,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onRetry: () -> Unit,
    onToggleFormat: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm), modifier = Modifier.fillMaxWidth()) {
        ControlButton("Back", onClick = onBack)
        ControlButton("-10s", onClick = onSeekBack)
        ControlButton(
            label = if (isPlaying) "Pause" else "Play",
            onClick = onPlayPause,
            primary = true,
            focusRequester = if (hasError) null else playFocusRequester,
            contentDescription = if (isPlaying) "Pause playback" else "Play playback",
        )
        ControlButton("+10s", onClick = onSeekForward)
        ControlButton(
            label = "Retry",
            onClick = onRetry,
            focusRequester = if (hasError) retryFocusRequester else null,
            contentDescription = "Retry playback",
        )
        ControlButton("TS/HLS", onClick = onToggleFormat, contentDescription = "Toggle stream format")
    }
}

@Composable
private fun ControlButton(
    label: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    focusRequester: FocusRequester? = null,
    contentDescription: String = label,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(StreamFlowRadius.sm)
    val modifier = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
    Button(
        onClick = onClick,
        modifier = modifier
            .height(StreamFlowSpacing.touchTargetMin)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .semantics { this.contentDescription = contentDescription }
            .border(if (focused) 2.dp else 1.dp, if (focused) StreamFlowColors.FocusRing else Color.Transparent, shape),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) StreamFlowColors.AccentPrimary else StreamFlowColors.SurfaceElevated,
            contentColor = if (primary) StreamFlowColors.TextInverse else StreamFlowColors.TextPrimary,
        ),
        shape = shape,
    ) { Text(label) }
}

private fun formatMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
