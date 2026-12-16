package com.streamflow.iptv.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.ui.theme.DeviceFormFactor
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowRadius
import com.streamflow.iptv.ui.theme.StreamFlowSpacing
import com.streamflow.iptv.ui.theme.StreamStatusKind

@Composable
fun Panel(modifier: Modifier, title: String, content: @Composable () -> Unit) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(StreamFlowRadius.md))
            .background(StreamFlowColors.Surface)
            .border(1.dp, StreamFlowColors.BorderSubtle, RoundedCornerShape(StreamFlowRadius.md))
            .padding(StreamFlowSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.md),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = StreamFlowColors.TextPrimary)
        content()
    }
}

@Composable
fun StatusBadge(kind: StreamStatusKind, modifier: Modifier = Modifier) {
    val (bg, fg) = when (kind) {
        StreamStatusKind.LIVE -> StreamFlowColors.LiveContainer to StreamFlowColors.Live
        StreamStatusKind.BUFFERING -> StreamFlowColors.BufferingContainer to StreamFlowColors.Buffering
        StreamStatusKind.ERROR -> StreamFlowColors.ErrorContainer to StreamFlowColors.Error
        StreamStatusKind.NEUTRAL -> StreamFlowColors.SurfaceMuted to StreamFlowColors.Neutral
    }
    Row(
        modifier = modifier.clip(RoundedCornerShape(StreamFlowRadius.pill)).background(bg)
            .border(1.dp, fg.copy(alpha = 0.6f), RoundedCornerShape(StreamFlowRadius.pill))
            .padding(horizontal = StreamFlowSpacing.md, vertical = StreamFlowSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(fg))
        Spacer(Modifier.width(StreamFlowSpacing.sm))
        Text(kind.label, color = fg, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun SelectableRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    minHeight: Dp,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(StreamFlowRadius.sm)
    val bg = if (focused || selected) StreamFlowColors.SurfaceElevated else StreamFlowColors.SurfaceMuted
    val border = when {
        focused -> StreamFlowColors.FocusRing
        selected -> StreamFlowColors.AccentPrimary
        else -> StreamFlowColors.BorderSubtle
    }
    Row(
        modifier = Modifier.fillMaxWidth().height(minHeight).clip(shape).background(bg)
            .border(if (focused) 2.dp else 1.dp, border, shape)
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = StreamFlowSpacing.lg, vertical = StreamFlowSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = StreamFlowColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = StreamFlowColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(StreamFlowColors.AccentPrimary))
    }
}

@Composable
fun ChannelRow(
    channel: LiveChannel,
    selected: Boolean,
    isFavorite: Boolean,
    isRecent: Boolean,
    formFactor: DeviceFormFactor,
    onSelect: () -> Unit,
    onPlay: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(StreamFlowRadius.sm)
    val borderColor = when {
        focused -> StreamFlowColors.FocusRing
        selected -> StreamFlowColors.AccentPrimary
        else -> StreamFlowColors.BorderSubtle
    }
    val bg = if (focused || selected) StreamFlowColors.SurfaceElevated else StreamFlowColors.SurfaceMuted
    val minHeight = if (formFactor == DeviceFormFactor.TV) StreamFlowSpacing.tvRowMinHeight else StreamFlowSpacing.mobileRowMinHeight
    Row(
        modifier = Modifier.fillMaxWidth().height(minHeight).clip(shape).background(bg)
            .border(if (focused) 2.dp else 1.dp, borderColor, shape)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onSelect)
            .padding(horizontal = StreamFlowSpacing.lg, vertical = StreamFlowSpacing.md)
            .semantics { contentDescription = "Channel ${channel.name}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(channel.name, style = MaterialTheme.typography.bodyLarge, color = StreamFlowColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = buildList {
                add("ID ${channel.streamId}")
                if (isRecent) add("Recent")
                if (isFavorite) add("Favorite")
            }.joinToString(" • ")
            Text(meta, style = MaterialTheme.typography.labelMedium, color = StreamFlowColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(StreamFlowSpacing.md))
        StatusBadge(kind = StreamStatusKind.NEUTRAL)
        Spacer(Modifier.width(StreamFlowSpacing.sm))
        Button(
            onClick = onPlay,
            colors = ButtonDefaults.buttonColors(containerColor = StreamFlowColors.AccentPrimary, contentColor = StreamFlowColors.TextInverse),
            modifier = Modifier.height(StreamFlowSpacing.touchTargetMin).focusable().semantics { contentDescription = "Play ${channel.name}" },
        ) { Text("Play") }
    }
}
