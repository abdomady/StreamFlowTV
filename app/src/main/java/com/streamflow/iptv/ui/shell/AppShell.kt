package com.streamflow.iptv.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.streamflow.iptv.domain.model.LiveChannel
import com.streamflow.iptv.domain.model.SeriesEpisode
import com.streamflow.iptv.domain.model.ContentType
import com.streamflow.iptv.domain.model.LibraryItem
import com.streamflow.iptv.domain.model.LibraryItemKind
import com.streamflow.iptv.domain.model.LibraryKey
import com.streamflow.iptv.ui.catalog.CatalogBrowseScreen
import com.streamflow.iptv.ui.catalog.SeriesBrowseViewModel
import com.streamflow.iptv.ui.catalog.VodBrowseViewModel
import com.streamflow.iptv.ui.account.AccountPanel
import com.streamflow.iptv.ui.account.AccountStatus
import com.streamflow.iptv.ui.account.AccountViewModel
import com.streamflow.iptv.ui.library.LibraryPanel
import com.streamflow.iptv.ui.library.LibraryViewModel
import com.streamflow.iptv.ui.live.BrowseContent
import com.streamflow.iptv.ui.live.EmptyState
import com.streamflow.iptv.ui.live.ErrorState
import com.streamflow.iptv.ui.live.HeaderBlock
import com.streamflow.iptv.ui.live.LiveBrowseStatus
import com.streamflow.iptv.ui.live.LiveBrowseViewModel
import com.streamflow.iptv.ui.live.LoadingState
import com.streamflow.iptv.ui.player.PlayerScreen
import com.streamflow.iptv.ui.player.PlayerViewModel
import com.streamflow.iptv.ui.session.SessionStore
import com.streamflow.iptv.ui.theme.DeviceFormFactor
import com.streamflow.iptv.ui.theme.ScreenOrientation
import com.streamflow.iptv.ui.theme.StreamFlowColors
import com.streamflow.iptv.ui.theme.StreamFlowRadius
import com.streamflow.iptv.ui.theme.StreamFlowSpacing
import com.streamflow.iptv.ui.theme.rememberDeviceFormFactor
import com.streamflow.iptv.ui.theme.rememberScreenOrientation
import com.streamflow.iptv.ui.theme.rememberScreenPadding

internal enum class RootDestination { BROWSE, VOD, SERIES, LIBRARY, ACCOUNT, PLAYER }

internal fun playerBackDestination(origin: RootDestination, hasServer: Boolean): RootDestination =
    if (hasServer) origin else RootDestination.ACCOUNT

@Composable
fun StreamFlowApp(
    browseViewModel: LiveBrowseViewModel,
    accountViewModel: AccountViewModel,
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    vodViewModel: VodBrowseViewModel,
    seriesViewModel: SeriesBrowseViewModel,
) {
    val formFactor = rememberDeviceFormFactor()
    val orientation = rememberScreenOrientation()
    val session by SessionStore.session.collectAsStateWithLifecycle()
    val hasServer = session.isAuthenticated
    var destination by rememberSaveable {
        mutableStateOf(if (hasServer) RootDestination.BROWSE else RootDestination.ACCOUNT)
    }
    var playerOrigin by rememberSaveable { mutableStateOf(RootDestination.BROWSE) }
    val browseState by browseViewModel.uiState.collectAsStateWithLifecycle()
    val accountState by accountViewModel.uiState.collectAsStateWithLifecycle()
    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val playerSession by playerViewModel.sessionFlow.collectAsStateWithLifecycle()
    val channels = browseViewModel.channels.collectAsLazyPagingItems()
    val vodItems = vodViewModel.items.collectAsLazyPagingItems()
    val seriesItems = seriesViewModel.items.collectAsLazyPagingItems()
    val vodState by vodViewModel.uiState.collectAsStateWithLifecycle()
    val seriesState by seriesViewModel.uiState.collectAsStateWithLifecycle()

    var handledAccountStatus by rememberSaveable { mutableStateOf(AccountStatus.IDLE) }
    var restoreAttempted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!restoreAttempted && !hasServer) {
            restoreAttempted = true
            accountViewModel.restoreSavedProfile()
        }
    }
    LaunchedEffect(hasServer) {
        if (!hasServer && destination != RootDestination.ACCOUNT) {
            destination = RootDestination.ACCOUNT
        }
    }
    LaunchedEffect(accountState.status, accountState.errorMessage, hasServer) {
        if (accountState.status == handledAccountStatus) return@LaunchedEffect
        when (accountState.status) {
            AccountStatus.READY -> if (hasServer) {
                browseViewModel.reportError(null)
                destination = RootDestination.BROWSE
            }
            AccountStatus.ERROR -> if (hasServer) {
                browseViewModel.reportError(accountState.errorMessage)
                destination = RootDestination.BROWSE
            }
            AccountStatus.LOADING, AccountStatus.IDLE -> Unit
        }
        handledAccountStatus = accountState.status
    }

    val browseFocus = remember { FocusRequester() }
    var browseFocusedOnce by remember { mutableStateOf(false) }
    LaunchedEffect(browseState.status, browseState.categories.isNotEmpty(), browseState.errorMessage, destination) {
        if (destination == RootDestination.BROWSE && !browseFocusedOnce && browseState.status != LiveBrowseStatus.LOADING) {
            browseFocusedOnce = runCatching { browseFocus.requestFocus() }.isSuccess
        }
    }

    fun playChannel(channel: LiveChannel) {
        if (!hasServer) {
            destination = RootDestination.ACCOUNT
            return
        }
        playerViewModel.play(channel, session)
        if (destination != RootDestination.LIBRARY) playerOrigin = RootDestination.BROWSE
        destination = RootDestination.PLAYER
    }

    fun playLibraryItem(item: LibraryItem) {
        if (!hasServer) {
            destination = RootDestination.ACCOUNT
            return
        }
        when (item.key.itemKind) {
            LibraryItemKind.LIVE -> {
                playerOrigin = RootDestination.LIBRARY
                playChannel(
                    LiveChannel(
                        streamId = item.key.streamId,
                        categoryId = item.categoryId.orEmpty(),
                        name = item.title,
                        streamIcon = item.imageUrl,
                        containerExtension = item.containerExtension,
                    ),
                )
            }
            LibraryItemKind.VOD -> {
                playerViewModel.playVod(
                    item.key.streamId,
                    item.title,
                    item.containerExtension,
                    session,
                    item.imageUrl,
                    item.categoryId,
                )
                playerOrigin = RootDestination.LIBRARY
                destination = RootDestination.PLAYER
            }
            LibraryItemKind.SERIES_EPISODE -> {
                playerViewModel.playSeriesEpisode(
                    SeriesEpisode(
                        seriesId = item.seriesId ?: 0,
                        episodeId = item.key.streamId,
                        season = item.season ?: 0,
                        episodeNum = item.episodeNum ?: 0,
                        title = item.title,
                        containerExtension = item.containerExtension,
                    ),
                    session,
                    item.imageUrl,
                    item.categoryId,
                )
                playerOrigin = RootDestination.LIBRARY
                destination = RootDestination.PLAYER
            }
            LibraryItemKind.SERIES -> Unit
        }
    }

    BackHandler(enabled = destination != RootDestination.BROWSE && hasServer) {
        destination = if (destination == RootDestination.PLAYER) {
            playerBackDestination(playerOrigin, hasServer)
        } else {
            RootDestination.BROWSE
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = StreamFlowColors.Canvas) {
        when (destination) {
            RootDestination.PLAYER -> PlayerScreen(
                state = playerState,
                session = playerSession,
                formFactor = formFactor,
                onBack = { destination = playerBackDestination(playerOrigin, hasServer) },
                onPlayPause = playerViewModel::togglePlayPause,
                onSeekBack = { playerViewModel.seekBy(-10_000) },
                onSeekForward = { playerViewModel.seekBy(10_000) },
                onRetry = playerViewModel::retry,
                onToggleFormat = playerViewModel::toggleFormat,
            )

            RootDestination.ACCOUNT -> ScreenScaffold(formFactor, if (hasServer) "Server" else "Add Server") {
                AccountPanel(
                    state = accountState,
                    formFactor = formFactor,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onPlaylistNameChange = accountViewModel::onPlaylistNameChange,
                    onHostChange = accountViewModel::onHostChange,
                    onUsernameChange = accountViewModel::onUsernameChange,
                    onPasswordChange = accountViewModel::onPasswordChange,
                    onSignInAndSync = accountViewModel::signInAndSync,
                    onRefreshSection = accountViewModel::refreshSection,
                )
                if (hasServer) {
                    NavButtons(destination, formFactor, onSelect = { destination = it })
                }
            }

            RootDestination.LIBRARY -> ScreenScaffold(formFactor, "Library") {
                LibraryPanel(
                    state = libraryState,
                    formFactor = formFactor,
                    orientation = orientation,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onSelectSection = libraryViewModel::selectSection,
                    onSelect = libraryViewModel::select,
                     onPlay = ::playLibraryItem,
                     onToggleFavorite = libraryViewModel::toggleFavorite,
                     onRemoveRecent = libraryViewModel::removeRecent,
                     onRetry = libraryViewModel::retry,
                 )
                NavButtons(destination, formFactor, onSelect = { destination = it })
            }

            RootDestination.VOD -> ScreenScaffold(formFactor, "VOD") {
                CatalogBrowseScreen(vodState, vodItems, Modifier.weight(1f), vodViewModel::onCategorySelected, vodViewModel::onQueryChange,
                        vodViewModel::onSelected, { item ->
                        playerViewModel.playVod(
                            item.id,
                            item.title,
                            item.extension,
                            session,
                            item.imageUrl,
                            item.categoryId,
                        )
                        playerOrigin = RootDestination.VOD
                        destination = RootDestination.PLAYER
                    }, { item ->
                        libraryViewModel.toggleFavorite(
                            LibraryItem(
                                LibraryKey(ContentType.VOD, LibraryItemKind.VOD, item.id),
                                item.title,
                                imageUrl = item.imageUrl,
                                categoryId = item.categoryId,
                                containerExtension = item.extension,
                            ),
                        )
                     }, {}, {}, { vodViewModel.retry(); vodItems.retry() },
                    isFavorite = { item ->
                        libraryState.favorites.any { it.key.contentType == ContentType.VOD && it.key.itemKind == LibraryItemKind.VOD && it.key.streamId == item.id }
                    },
                    isTv = formFactor == DeviceFormFactor.TV)
                NavButtons(destination, formFactor) { destination = it }
            }

            RootDestination.SERIES -> ScreenScaffold(formFactor, "Series") {
                CatalogBrowseScreen(seriesState, seriesItems, Modifier.weight(1f), seriesViewModel::onCategorySelected, seriesViewModel::onQueryChange,
                    seriesViewModel::onSelected, {}, { item ->
                        libraryViewModel.toggleFavorite(
                            LibraryItem(
                                LibraryKey(ContentType.SERIES, LibraryItemKind.SERIES, item.id),
                                item.title,
                                imageUrl = item.imageUrl,
                                categoryId = item.categoryId,
                            ),
                        )
                     }, { episode: SeriesEpisode ->
                        playerViewModel.playSeriesEpisode(
                            episode,
                            session,
                            seriesState.selected?.imageUrl,
                            seriesState.selected?.categoryId,
                        )
                        playerOrigin = RootDestination.SERIES
                        destination = RootDestination.PLAYER
                     }, seriesViewModel::onSeasonSelected, { seriesViewModel.retry(); seriesItems.retry() }, seriesViewModel::retryEpisodes,
                    isFavorite = { item ->
                        libraryState.favorites.any { it.key.contentType == ContentType.SERIES && it.key.itemKind == LibraryItemKind.SERIES && it.key.streamId == item.id }
                    },
                    isTv = formFactor == DeviceFormFactor.TV)
                NavButtons(destination, formFactor) { destination = it }
            }

            RootDestination.BROWSE -> {
                val padding = rememberScreenPadding(formFactor)
                val sectionGap = if (orientation == ScreenOrientation.LANDSCAPE) StreamFlowSpacing.md else StreamFlowSpacing.lg
                Column(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    verticalArrangement = Arrangement.spacedBy(sectionGap),
                ) {
                    HeaderBlock(state = browseState, onQueryChange = browseViewModel::onQueryChange, onRetry = { browseViewModel.refresh(); channels.retry() })
                    NavButtons(destination, formFactor, onSelect = { destination = it })
                    when (browseState.status) {
                        LiveBrowseStatus.LOADING -> LoadingState(formFactor)
                        LiveBrowseStatus.ERROR -> ErrorState(browseState.errorMessage, { browseViewModel.refresh(); channels.retry() }, browseFocus)
                        LiveBrowseStatus.EMPTY -> EmptyState({ browseViewModel.refresh(); channels.retry() }, browseFocus)
                        LiveBrowseStatus.READY -> BrowseContent(
                            state = browseState,
                            channels = channels,
                            formFactor = formFactor,
                            orientation = orientation,
                            initialFocus = browseFocus,
                            onCategorySelected = browseViewModel::onCategorySelected,
                            onChannelSelected = browseViewModel::onChannelSelected,
                            onPlay = ::playChannel,
                            onRetry = { browseViewModel.refresh(); channels.retry() },
                        )
                    }
                }
            }
        }
    }
}

