package com.streamflow.iptv.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.streamflow.iptv.ui.theme.DeviceFormFactor
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowRadius
import com.streamflow.iptv.ui.theme.StreamFlowSpacing
import com.streamflow.iptv.ui.theme.rememberScreenPadding

@Composable
fun ScreenScaffold(formFactor: DeviceFormFactor, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(rememberScreenPadding(formFactor)),
        verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.lg),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = StreamFlowColors.TextPrimary)
        content()
    }
}

@Composable
internal fun NavButtons(current: RootDestination, formFactor: DeviceFormFactor, onSelect: (RootDestination) -> Unit) {
    val destinations = listOf(
        "Live TV" to RootDestination.BROWSE,
        "VOD" to RootDestination.VOD,
        "Series" to RootDestination.SERIES,
        "Library" to RootDestination.LIBRARY,
        "Server" to RootDestination.ACCOUNT,
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(destinations, key = { it.second.name }) { (label, destination) ->
            Button(
                onClick = { onSelect(destination) },
                modifier = Modifier.height(
                    if (formFactor == DeviceFormFactor.TV) StreamFlowSpacing.categoryItemMinHeight
                    else StreamFlowSpacing.touchTargetMin,
                ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (current == destination) StreamFlowColors.AccentPrimary else StreamFlowColors.SurfaceElevated,
                    contentColor = if (current == destination) StreamFlowColors.TextInverse else StreamFlowColors.TextPrimary,
                ),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(StreamFlowRadius.sm),
            ) { Text(label) }
        }
    }
}
