package com.streamflow.iptv

import android.app.PictureInPictureParams
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.streamflow.iptv.data.local.AppDatabase
import com.streamflow.iptv.data.remote.NetworkClientProvider
import com.streamflow.iptv.data.remote.RemoteConfigRepository
import com.streamflow.iptv.data.remote.XtreamAuthService
import com.streamflow.iptv.data.remote.XtreamCatalogService
import com.streamflow.iptv.data.repository.FileServerProfileRepository
import com.streamflow.iptv.data.repository.OnDemandCatalogSyncRepository
import com.streamflow.iptv.data.repository.RoomLiveCatalogReadRepository
import com.streamflow.iptv.data.repository.RoomUserLibraryRepository
import com.streamflow.iptv.data.repository.RoomVodCatalogRepository
import com.streamflow.iptv.data.repository.RoomSeriesCatalogRepository
import com.streamflow.iptv.domain.service.CatalogSection
import com.streamflow.iptv.domain.usecase.AuthenticateXtreamUseCase
import com.streamflow.iptv.ui.catalog.VodBrowseViewModel
import com.streamflow.iptv.ui.catalog.SeriesBrowseViewModel
import com.streamflow.iptv.player.StreamFlowPlayerSession
import com.streamflow.iptv.ui.account.AccountViewModel
import com.streamflow.iptv.ui.library.LibraryViewModel
import com.streamflow.iptv.ui.live.LiveBrowseViewModel
import com.streamflow.iptv.ui.player.PlayerViewModel
import com.streamflow.iptv.ui.player.PlayerViewModelFactory
import com.streamflow.iptv.ui.session.CatalogNetworkLoader
import com.streamflow.iptv.ui.session.CatalogSessionCredentialsProvider
import com.streamflow.iptv.ui.shell.StreamFlowApp
import com.streamflow.iptv.ui.theme.StreamFlowTVTheme

class MainActivity : ComponentActivity() {
    private val database by lazy { AppDatabase.getInstance(applicationContext) }
    private val okHttp by lazy { NetworkClientProvider.provideOkHttpClient() }
    private val json by lazy { NetworkClientProvider.provideLenientJson() }
    private val remoteConfigRepo by lazy { RemoteConfigRepository(applicationContext, okHttp, json) }
    private val serverProfileRepo by lazy { FileServerProfileRepository(applicationContext, json) }
    private val authService by lazy { XtreamAuthService(okHttp, json) }
    private val catalogService by lazy { XtreamCatalogService(okHttp, json) }
    private val onDemandCatalogSync by lazy { OnDemandCatalogSyncRepository(database, catalogService) }
    private val catalogReadRepository by lazy { RoomLiveCatalogReadRepository(database) }
    private val vodCatalogRepository by lazy { RoomVodCatalogRepository(database) }
    private val seriesCatalogRepository by lazy { RoomSeriesCatalogRepository(database) }
    private val userLibraryRepository by lazy { RoomUserLibraryRepository(database) }
    private val authenticateUseCase by lazy { AuthenticateXtreamUseCase(remoteConfigRepo, authService) }
    private val liveNetworkLoader by lazy {
        CatalogNetworkLoader(CatalogSection.LIVE, onDemandCatalogSync, CatalogSessionCredentialsProvider)
    }
    private val vodNetworkLoader by lazy {
        CatalogNetworkLoader(CatalogSection.VOD, onDemandCatalogSync, CatalogSessionCredentialsProvider)
    }
    private val seriesNetworkLoader by lazy {
        CatalogNetworkLoader(CatalogSection.SERIES, onDemandCatalogSync, CatalogSessionCredentialsProvider)
    }

    private val browseViewModel: LiveBrowseViewModel by viewModels {
        LiveBrowseViewModel.Factory(catalogReadRepository, liveNetworkLoader)
    }
    private val accountViewModel: AccountViewModel by viewModels {
        AccountViewModel.Factory(
            authenticateUseCase,
            serverProfileRepo,
            onDemandCatalogSync,
            CatalogSessionCredentialsProvider,
        )
    }
    private val libraryViewModel: LibraryViewModel by viewModels {
        LibraryViewModel.Factory(userLibraryRepository)
    }
    private val playerViewModel: PlayerViewModel by viewModels {
        PlayerViewModelFactory(userLibraryRepository) {
            StreamFlowPlayerSession(applicationContext, okHttp)
        }
    }
    private val vodViewModel: VodBrowseViewModel by viewModels {
        VodBrowseViewModel.Factory(vodCatalogRepository, vodNetworkLoader)
    }
    private val seriesViewModel: SeriesBrowseViewModel by viewModels {
        SeriesBrowseViewModel.Factory(seriesCatalogRepository, seriesNetworkLoader)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StreamFlowTVTheme {
                StreamFlowApp(
                    browseViewModel = browseViewModel,
                    accountViewModel = accountViewModel,
                    libraryViewModel = libraryViewModel,
                    playerViewModel = playerViewModel,
                    vodViewModel = vodViewModel,
                    seriesViewModel = seriesViewModel,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        playerViewModel.onAppForeground()
        playerViewModel.session.bindWindow(window)
    }

    override fun onResume() {
        super.onResume()
        playerViewModel.session.bindWindow(window)
    }

    override fun onPause() { super.onPause() }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val session = playerViewModel.session
        val hasPlayback = session.player.playWhenReady || session.player.isPlaying
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasPlayback && !isInPictureInPictureMode) {
            runCatching { enterPictureInPictureMode(PictureInPictureParams.Builder().build()) }
        }
    }

    override fun onStop() {
        val session = playerViewModel.session
        session.bindWindow(null)
        if (!isInPictureInPictureMode && !isChangingConfigurations) {
            playerViewModel.onAppBackground()
            session.onStop()
        }
        super.onStop()
    }

    override fun onDestroy() {
        val session = playerViewModel.session
        if (isChangingConfigurations.not() && !isInPictureInPictureMode) session.onStop()
        super.onDestroy()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        playerViewModel.onPictureInPictureModeChanged(isInPictureInPictureMode)
    }
}
