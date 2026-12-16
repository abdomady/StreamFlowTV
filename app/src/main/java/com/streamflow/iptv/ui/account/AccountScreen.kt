package com.streamflow.iptv.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.streamflow.iptv.domain.service.CatalogSection
import com.streamflow.iptv.ui.live.Panel
import com.streamflow.iptv.ui.live.StatusBadge
import com.streamflow.iptv.ui.theme.DeviceFormFactor
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowRadius
import com.streamflow.iptv.ui.theme.StreamFlowSpacing
import com.streamflow.iptv.ui.theme.StreamStatusKind

@Composable
fun AccountPanel(
    state: AccountUiState,
    formFactor: DeviceFormFactor,
    modifier: Modifier = Modifier,
    onPlaylistNameChange: (String) -> Unit,
    onHostChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSignInAndSync: () -> Unit,
    onRefreshSection: (CatalogSection) -> Unit,
) {
    val focus = remember { FocusRequester() }
    var didFocus by remember { mutableStateOf(false) }
    LaunchedEffect(state.status) {
        if (!didFocus) {
            didFocus = runCatching { focus.requestFocus() }.isSuccess
        }
    }
    Panel(modifier = modifier, title = "Xtream Server") {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(StreamFlowSpacing.md),
        ) {
            val statusKind = when (state.status) {
                AccountStatus.READY -> StreamStatusKind.LIVE
                AccountStatus.LOADING -> StreamStatusKind.BUFFERING
                AccountStatus.ERROR -> StreamStatusKind.ERROR
                AccountStatus.IDLE -> StreamStatusKind.NEUTRAL
            }
            StatusBadge(kind = statusKind)
            if (state.account != null) {
                val playlistLabel = state.playlistName.ifBlank { "Untitled playlist" }
                Text(
                    "Playlist: $playlistLabel",
                    color = StreamFlowColors.TextPrimary,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "Host: ${state.account.resolvedHost}",
                    color = StreamFlowColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            OutlinedTextField(
                value = state.playlistName,
                onValueChange = onPlaylistNameChange,
                singleLine = true,
                label = { Text("Playlist Name") },
                placeholder = { Text("e.g. Living Room IPTV") },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                colors = fieldColors(),
            )
            OutlinedTextField(
                value = state.host,
                onValueChange = onHostChange,
                singleLine = true,
                label = { Text("Host") },
                placeholder = { Text("panel.example.com:8080") },
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors(),
            )
            Text(
                "Use host:port or a full URL, with or without a port.",
                color = StreamFlowColors.TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            OutlinedTextField(
                value = state.username,
                onValueChange = onUsernameChange,
                singleLine = true,
                label = { Text("Username") },
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors(),
            )
            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                singleLine = true,
                label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors(),
            )
            state.statusMessage?.let { Text(it, color = StreamFlowColors.Buffering, style = MaterialTheme.typography.bodyMedium) }
            state.errorMessage?.let { Text(it, color = StreamFlowColors.Error, style = MaterialTheme.typography.bodyMedium) }
            state.lastSyncReport?.let {
                Text(
                    "Live: ${it.categoriesUpserted} categories, ${it.channelsUpserted} channels cached",
                    color = StreamFlowColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            state.lastVodSyncReport?.let {
                Text(
                    "VOD: ${it.categoriesUpserted} categories, ${it.itemsUpserted} titles cached",
                    color = StreamFlowColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            state.lastSeriesSyncReport?.let {
                Text(
                    "Series: ${it.categoriesUpserted} categories, ${it.seriesUpserted} shows cached; " +
                        "${it.episodesUpserted} episodes, ${it.episodeSeriesFailures} series skipped",
                    color = StreamFlowColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                "Catalog sections refresh independently. Cached titles stay visible if a refresh fails.",
                color = StreamFlowColors.TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            CatalogSection.entries.forEach { section ->
                CatalogSyncRow(
                    section = section,
                    state = state.catalogSectionStates[section] ?: CatalogSectionSyncState(),
                    enabled = state.account != null,
                    onRefresh = { onRefreshSection(section) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(StreamFlowSpacing.md), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onSignInAndSync,
                    enabled = state.status != AccountStatus.LOADING,
                    modifier = Modifier.height(StreamFlowSpacing.touchTargetMin).weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StreamFlowColors.AccentPrimary,
                        contentColor = StreamFlowColors.TextInverse,
                    ),
                    shape = RoundedCornerShape(StreamFlowRadius.sm),
                ) {
                    Text(if (state.status == AccountStatus.LOADING) "Working..." else "Add Server & Sync")
                }
            }
            if (formFactor == DeviceFormFactor.TV) {
                Text(
                    "Tip: use D-Pad to move between fields and press OK to activate.",
                    color = StreamFlowColors.TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun CatalogSyncRow(
    section: CatalogSection,
    state: CatalogSectionSyncState,
    enabled: Boolean,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(StreamFlowSpacing.sm),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "${section.name} catalog: ${state.status.name}",
                color = StreamFlowColors.TextPrimary,
                style = MaterialTheme.typography.bodyMedium,
            )
            state.errorMessage?.let {
                Text(it, color = StreamFlowColors.Error, style = MaterialTheme.typography.labelMedium)
            }
        }
        Button(
            onClick = onRefresh,
            enabled = enabled && state.status != CatalogSectionStatus.LOADING,
            colors = ButtonDefaults.buttonColors(
                containerColor = StreamFlowColors.SurfaceElevated,
                contentColor = StreamFlowColors.TextPrimary,
            ),
        ) { Text("Refresh") }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = StreamFlowColors.FocusRing,
    unfocusedBorderColor = StreamFlowColors.BorderSubtle,
    focusedContainerColor = StreamFlowColors.SurfaceElevated,
    unfocusedContainerColor = StreamFlowColors.SurfaceMuted,
    focusedTextColor = StreamFlowColors.TextPrimary,
    unfocusedTextColor = StreamFlowColors.TextPrimary,
    focusedLabelColor = StreamFlowColors.AccentPrimary,
    unfocusedLabelColor = StreamFlowColors.TextSecondary,
    cursorColor = StreamFlowColors.AccentPrimary,
)
