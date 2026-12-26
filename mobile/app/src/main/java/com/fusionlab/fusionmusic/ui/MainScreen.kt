package com.fusionlab.fusionmusic.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.account.DesktopScanScreen
import com.fusionlab.fusionmusic.ui.account.LoginScreen
import com.fusionlab.fusionmusic.ui.account.WebLoginScreen
import com.fusionlab.fusionmusic.ui.album.AlbumScreen
import com.fusionlab.fusionmusic.ui.artist.ArtistScreen
import com.fusionlab.fusionmusic.ui.components.AppBackground
import com.fusionlab.fusionmusic.ui.components.LocalOpenSettings
import com.fusionlab.fusionmusic.ui.components.MiniPlayer
import com.fusionlab.fusionmusic.ui.discover.DiscoverScreen
import com.fusionlab.fusionmusic.ui.discover.PlaylistDetailScreen
import com.fusionlab.fusionmusic.ui.download.DownloadOptionsDialog
import com.fusionlab.fusionmusic.ui.download.DownloadsScreen
import com.fusionlab.fusionmusic.ui.legal.LegalDocumentScreen
import com.fusionlab.fusionmusic.ui.legal.LegalTab
import com.fusionlab.fusionmusic.ui.library.LibraryScreen
import com.fusionlab.fusionmusic.ui.navigation.CatalogNavigator
import com.fusionlab.fusionmusic.ui.navigation.LocalCatalogNavigator
import com.fusionlab.fusionmusic.ui.navigation.LocalPlayerNavigator
import com.fusionlab.fusionmusic.ui.navigation.PlayerNavigator
import com.fusionlab.fusionmusic.ui.navigation.FusionNavigationBar
import com.fusionlab.fusionmusic.ui.navigation.FusionNavigationRail
import com.fusionlab.fusionmusic.ui.navigation.Routes
import com.fusionlab.fusionmusic.ui.navigation.TopDestination
import com.fusionlab.fusionmusic.ui.player.NowPlayingScreen
import com.fusionlab.fusionmusic.ui.player.QueueSheet
import com.fusionlab.fusionmusic.ui.roam.RoamScreen
import com.fusionlab.fusionmusic.ui.search.SearchScreen
import com.fusionlab.fusionmusic.ui.settings.SettingsScreen
import com.fusionlab.fusionmusic.ui.theme.FusionChrome
import com.fusionlab.fusionmusic.ui.theme.LocalFusionChrome
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(container: AppContainer) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: TopDestination.DISCOVER.route
    val topLevel = TopDestination.entries.firstOrNull { it.route == route }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val pendingDownload by container.downloadRepository.pendingTrack.collectAsStateWithLifecycle()
    val configRevision by container.config.revisions.collectAsStateWithLifecycle()
    var queueOpen by rememberSaveable { mutableStateOf(false) }
    val backgroundImage = remember(configRevision) {
        if (container.config.getString("appearance.background", "solid") == "image") {
            container.config.getString("appearance.background_image", "")
        } else {
            ""
        }
    }
    val backgroundOpacity = remember(configRevision) {
        container.config.getInt("appearance.background_opacity", 85)
    }
    val backgroundBlur = remember(configRevision) {
        container.config.getInt("appearance.background_blur", 10)
    }
    val backgroundScrim = remember(configRevision) {
        container.config.getInt("appearance.background_scrim", 30)
    }
    val surfaceTop = remember(configRevision) {
        (container.config.getInt("appearance.surface_overlay", 35) / 100f).coerceIn(0.2f, 1f)
    }
    val surfaceBottom = remember(configRevision) {
        (container.config.getInt("appearance.surface_bottom", 40) / 100f).coerceIn(0.2f, 1f)
    }
    val chrome = remember(backgroundImage, surfaceTop, surfaceBottom) {
        FusionChrome(
            hasBackgroundImage = backgroundImage.isNotBlank(),
            topBarAlpha = surfaceTop,
            bottomBarAlpha = surfaceBottom
        )
    }
    val openTopLevel: (TopDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(container.playbackRepository) {
        container.playbackRepository.snapshot
            .map { it.error }
            .distinctUntilChanged()
            .collect { message ->
                if (message != null) {
                    snackbar.showSnackbar(message)
                    container.playbackRepository.setError(null)
                }
            }
    }

    CompositionLocalProvider(
        LocalFusionChrome provides chrome,
        LocalOpenSettings provides { navController.navigate(Routes.SETTINGS) },
        LocalCatalogNavigator provides CatalogNavigator(
            openArtist = { id, name -> navController.navigate(Routes.artist(id, name)) },
            openAlbum = { id, name, artist -> navController.navigate(Routes.album(id, name, artist)) }
        ),
        LocalPlayerNavigator provides PlayerNavigator {
            when (route) {
                Routes.NOW_PLAYING -> Unit
                else -> {
                    if (!navController.popBackStack(Routes.NOW_PLAYING, false)) {
                        navController.navigate(Routes.NOW_PLAYING) { launchSingleTop = true }
                    }
                }
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AppBackground(
                imagePath = backgroundImage,
                opacity = backgroundOpacity,
                blurRadius = backgroundBlur,
                scrim = backgroundScrim
            )
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val wide = maxWidth >= 720.dp
                Row(modifier = Modifier.fillMaxSize()) {
                    if (wide && topLevel != null) {
                        FusionNavigationRail(
                            selected = route,
                            onSelect = openTopLevel,
                            bottomBarAlpha = surfaceBottom
                        )
                    }
                    Scaffold(
                        modifier = if (wide) Modifier.weight(1f) else Modifier.fillMaxSize(),
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbar,
                                modifier = if (topLevel == null) {
                                    Modifier.navigationBarsPadding()
                                } else {
                                    Modifier
                                }
                            )
                        },
                        bottomBar = {
                            if (topLevel != null) {
                                if (wide) {
                                    Column(modifier = Modifier.navigationBarsPadding()) {
                                        MiniPlayer(
                                            repository = container.playbackRepository,
                                            onOpen = {
                                                navController.navigate(Routes.NOW_PLAYING) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onToggle = { PlaybackController.toggle(context) },
                                            onNext = { PlaybackController.next(context) }
                                        )
                                    }
                                } else {
                                    Column {
                                        MiniPlayer(
                                            repository = container.playbackRepository,
                                            onOpen = {
                                                navController.navigate(Routes.NOW_PLAYING) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onToggle = { PlaybackController.toggle(context) },
                                            onNext = { PlaybackController.next(context) }
                                        )
                                        FusionNavigationBar(
                                            selected = route,
                                            bottomBarAlpha = surfaceBottom,
                                            onSelect = openTopLevel
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = TopDestination.DISCOVER.route,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            composable(TopDestination.DISCOVER.route) {
                                DiscoverScreen(
                                    container = container,
                                    onOpenPlaylist = { playlistId ->
                                        navController.navigate("playlist/" + playlistId)
                                    },
                                    onOpenRoam = { navController.navigate(Routes.ROAM) },
                                    onOpenSearch = { openTopLevel(TopDestination.SEARCH) }
                                )
                            }
                            composable(Routes.ROAM) {
                                RoamScreen(
                                    container = container,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(TopDestination.SEARCH.route) {
                                SearchScreen(container)
                            }
                            composable(TopDestination.LIBRARY.route) {
                                LibraryScreen(
                                    container = container,
                                    onBrowse = { openTopLevel(TopDestination.SEARCH) },
                                    onOpenLogin = { navController.navigate(Routes.LOGIN) }
                                )
                            }
                            composable(TopDestination.DOWNLOADS.route) {
                                DownloadsScreen(
                                    container = container,
                                    onBrowse = { openTopLevel(TopDestination.SEARCH) }
                                )
                            }
                            composable(Routes.NOW_PLAYING) {
                                NowPlayingScreen(
                                    container = container,
                                    onBack = { navController.popBackStack() },
                                    onQueue = { queueOpen = true }
                                )
                            }
                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    container,
                                    onBack = { navController.popBackStack() },
                                    onLogin = { navController.navigate(Routes.LOGIN) },
                                    onDesktopScan = { navController.navigate(Routes.DESKTOP_SCAN) },
                                    onOpenTerms = { navController.navigate(Routes.LEGAL_TERMS) },
                                    onOpenPrivacy = { navController.navigate(Routes.LEGAL_PRIVACY) }
                                )
                            }
                            composable(Routes.LEGAL_TERMS) {
                                LegalDocumentScreen(
                                    legal = container.legal,
                                    initialTab = LegalTab.TERMS,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(Routes.LEGAL_PRIVACY) {
                                LegalDocumentScreen(
                                    legal = container.legal,
                                    initialTab = LegalTab.PRIVACY,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(Routes.LOGIN) {
                                LoginScreen(
                                    container,
                                    onBack = { navController.popBackStack() },
                                    onDesktopScan = { navController.navigate(Routes.DESKTOP_SCAN) },
                                    onWebLogin = { navController.navigate(Routes.WEB_LOGIN) }
                                )
                            }
                            composable(Routes.WEB_LOGIN) {
                                WebLoginScreen(
                                    container,
                                    onBack = { navController.popBackStack() },
                                    onLoggedIn = {
                                        if (!navController.popBackStack(Routes.LOGIN, true)) {
                                            navController.popBackStack()
                                        }
                                    }
                                )
                            }
                            composable(Routes.DESKTOP_SCAN) {
                                DesktopScanScreen(
                                    container,
                                    onBack = { navController.popBackStack() },
                                    onLoggedIn = {
                                        if (!navController.popBackStack(Routes.LOGIN, true)) {
                                            navController.popBackStack()
                                        }
                                    }
                                )
                            }
                            composable(
                                route = Routes.PLAYLIST_DETAIL,
                                arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                            ) { entry ->
                                val playlistId = entry.arguments?.getString("playlistId") ?: ""
                                PlaylistDetailScreen(
                                    container = container,
                                    playlistId = playlistId,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(
                                route = Routes.ARTIST_DETAIL,
                                arguments = listOf(
                                    navArgument("artistId") { type = NavType.StringType },
                                    navArgument("name") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    }
                                )
                            ) { entry ->
                                ArtistScreen(
                                    container = container,
                                    artistId = (entry.arguments?.getString("artistId") ?: "").takeUnless { it == Routes.EMPTY_ID } ?: "",
                                    artistName = entry.arguments?.getString("name") ?: "",
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(
                                route = Routes.ALBUM_DETAIL,
                                arguments = listOf(
                                    navArgument("albumId") { type = NavType.StringType },
                                    navArgument("name") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                    navArgument("artist") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    }
                                )
                            ) { entry ->
                                AlbumScreen(
                                    container = container,
                                    albumId = (entry.arguments?.getString("albumId") ?: "").takeUnless { it == Routes.EMPTY_ID } ?: "",
                                    albumName = entry.arguments?.getString("name") ?: "",
                                    artistName = entry.arguments?.getString("artist") ?: "",
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }

            if (pendingDownload != null) {
                DownloadOptionsDialog(
                    track = pendingDownload ?: return@Box,
                    defaultQuality = container.config.getString("download.quality", "320k"),
                    onDismiss = { container.downloadRepository.clearRequest() },
                    onConfirm = { quality ->
                        val track = pendingDownload
                        if (track != null) {
                            container.downloadRepository.enqueue(listOf(track), quality)
                        }
                        container.downloadRepository.clearRequest()
                    }
                )
            }

            if (queueOpen) {
                QueueSheet(
                    container = container,
                    onDismiss = { queueOpen = false }
                )
            }
        }
    }
}
