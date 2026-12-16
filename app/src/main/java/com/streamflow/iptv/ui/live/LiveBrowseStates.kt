package com.streamflow.iptv.ui.live

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.streamflow.iptv.ui.theme.DeviceFormFactor
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowRadius
import com.streamflow.iptv.ui.theme.StreamFlowSpacing

@Composable
fun LoadingState(formFactor: DeviceFormFactor) {
    val rows = if (formFactor == DeviceFormFactor.TV) 7 else 6
    val rowHeight = if (formFactor == DeviceFormFactor.TV) StreamFlowSpacing.tvRowMinHeight else StreamFlowSpacing.mobileRowMinHeight
    Column(verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm)) {
        repeat(rows) { index ->
            SkeletonRow(widthFraction = if (index % 2 == 0) 1f else 0.82f, rowHeight = rowHeight)
        }
    }
}

@Composable
private fun SkeletonRow(widthFraction: Float, rowHeight: androidx.compose.ui.unit.Dp = StreamFlowSpacing.tvRowMinHeight) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "alpha",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(rowHeight)
            .clip(RoundedCornerShape(StreamFlowRadius.sm))
            .background(StreamFlowColors.SurfaceMuted.copy(alpha = alpha))
            .border(1.dp, StreamFlowColors.BorderSubtle, RoundedCornerShape(StreamFlowRadius.sm)),
    )
}

@Composable
fun SkeletonList() {
    Column(verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm)) {
        repeat(5) { SkeletonRow(widthFraction = if (it == 0) 1f else 0.9f, rowHeight = StreamFlowSpacing.mobileRowMinHeight) }
    }
}

@Composable
fun ErrorState(message: String?, onRetry: () -> Unit, focusRequester: FocusRequester) {
    StateCard(
        title = "Can't load live TV",
        body = message ?: "Check your connection or configured server, then try again.",
        actionLabel = "Retry",
        onAction = onRetry,
        actionRequester = focusRequester,
        isError = true,
    )
}

@Composable
fun EmptyState(onRetry: () -> Unit, focusRequester: FocusRequester) {
    StateCard(
        title = "No live channels yet",
        body = "When a playlist sync completes, categories and channels will appear here.",
        actionLabel = "Refresh",
        onAction = onRetry,
        actionRequester = focusRequester,
        isError = false,
    )
}

@Composable
fun ErrorInline(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(StreamFlowRadius.sm))
            .background(StreamFlowColors.ErrorContainer)
            .border(1.dp, StreamFlowColors.Error, RoundedCornerShape(StreamFlowRadius.sm))
            .padding(StreamFlowSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(message, color = StreamFlowColors.TextPrimary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = StreamFlowColors.Error, contentColor = StreamFlowColors.TextInverse)) {
            Text("Retry")
        }
    }
}

@Composable
fun InlineError(message: String, onRetry: () -> Unit) { ErrorInline(message, onRetry) }

@Composable
fun EmptyInline(title: String, body: String) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(StreamFlowRadius.sm))
            .background(StreamFlowColors.SurfaceMuted)
            .border(1.dp, StreamFlowColors.BorderSubtle, RoundedCornerShape(StreamFlowRadius.sm))
            .padding(StreamFlowSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.xs),
    ) {
        Text(title, color = StreamFlowColors.TextPrimary, style = MaterialTheme.typography.bodyLarge)
        Text(body, color = StreamFlowColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun LoadingInline(message: String) {
    Text(message, color = StreamFlowColors.Buffering, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun StateCard(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    actionRequester: FocusRequester,
    isError: Boolean,
) {
    val border = if (isError) StreamFlowColors.Error else StreamFlowColors.BorderStrong
    val bg = if (isError) StreamFlowColors.ErrorContainer else StreamFlowColors.Surface
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(StreamFlowRadius.lg)).background(bg)
            .border(1.dp, border, RoundedCornerShape(StreamFlowRadius.lg)).padding(StreamFlowSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.md),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = StreamFlowColors.TextPrimary)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = StreamFlowColors.TextSecondary)
        Button(
            onClick = onAction,
            modifier = Modifier.focusRequester(actionRequester).height(StreamFlowSpacing.touchTargetMin),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isError) StreamFlowColors.Error else StreamFlowColors.AccentPrimary,
                contentColor = StreamFlowColors.TextInverse,
            ),
        ) { Text(actionLabel) }
    }
}
