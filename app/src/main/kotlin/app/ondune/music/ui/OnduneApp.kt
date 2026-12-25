package app.ondune.music.ui

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.absoluteValue
import app.ondune.music.ui.theme.OnduneEasing
import app.ondune.music.ui.theme.OnduneSprings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.AppAmbientMeshBackdrop
import app.ondune.music.ui.graphics.LiquidGlassSurface
import app.ondune.music.ui.graphics.LiquidGlassToaster
import app.ondune.music.ui.graphics.LocalAppHazeState
import app.ondune.music.ui.graphics.OnduneSplashOverlay
import app.ondune.music.ui.graphics.ThemeRevealOverlay
import app.ondune.music.ui.theme.LyricAlignMode
import app.ondune.music.ui.theme.LyricFontScale
import app.ondune.music.ui.graphics.captureViewSnapshot
import app.ondune.music.ui.graphics.rememberArtworkAtmosphere
import app.ondune.music.ui.player.AppUpdateDialog
import app.ondune.music.ui.player.AudioFxSheet
import app.ondune.music.ui.player.CdShelfOverlay
import app.ondune.music.ui.player.CommentsSheet
import app.ondune.music.ui.player.FloatingMiniPlayer
import app.ondune.music.ui.player.FullPlayerOverlay
import app.ondune.music.ui.player.QualityPickerSheet
import app.ondune.music.ui.player.SongActionSheet
import app.ondune.music.ui.screens.AccountScreen
import app.ondune.music.ui.screens.ArtistDetailScreen
import app.ondune.music.ui.screens.BrowseScreen
import app.ondune.music.ui.screens.CollectionDetailScreen
import app.ondune.music.ui.screens.DownloadsScreen
import app.ondune.music.ui.screens.HomeScreen
import app.ondune.music.ui.screens.LibraryScreen
import app.ondune.music.ui.screens.SearchScreen
import app.ondune.music.ui.screens.SettingsScreen
import app.ondune.music.ui.state.ArtistViewModel
import app.ondune.music.ui.state.AuthViewModel
import app.ondune.music.ui.state.BrowseViewModel
import app.ondune.music.ui.state.CollectionKind
import app.ondune.music.ui.state.CollectionViewModel
import app.ondune.music.ui.state.DownloadsViewModel
import app.ondune.music.ui.state.HomeViewModel
import app.ondune.music.ui.state.LibraryViewModel
import app.ondune.music.ui.state.OnduneAppViewModel
import app.ondune.music.ui.state.SearchViewModel
import app.ondune.music.ui.theme.AppThemeMode
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.OnduneTheme
import app.ondune.music.ui.theme.applePressable
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.delay

/**
 * MusicOne 2-Tab Split Liquid Glass Navigation (首页 + 我的) leaving generous spacious room for MiniPlayer!
 */
private enum class MainTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("tab_home", "首页", Icons.Rounded.Home),
    LIBRARY("tab_library", "我的", Icons.Rounded.Person),
}

private data class SongSheetRequest(
    val song: Song,
    val showRemove: Boolean = false,
    val onRemove: (() -> Unit)? = null,
)

private data class ThemeRevealRequest(
    val snapshot: ImageBitmap?,
    val origin: Offset,
    val fallbackBackground: Color,
)

@Composable
fun OnduneApp(
    onDarkSystemBarsChange: (Boolean) -> Unit = {},
    appViewModel: OnduneAppViewModel = hiltViewModel(),
) {
    val uiPrefs by appViewModel.uiPrefs.collectAsStateWithLifecycle()
    val playback by appViewModel.playbackState.collectAsStateWithLifecycle()
    val dspTelemetry by appViewModel.dspTelemetry.collectAsStateWithLifecycle()
    val customEqGains by appViewModel.customEqGains.collectAsStateWithLifecycle()
    val streamCacheStats by appViewModel.streamCacheStats.collectAsStateWithLifecycle()
    val webDavConfig by appViewModel.webDavConfig.collectAsStateWithLifecycle()
    val backupBusy by appViewModel.backupBusy.collectAsStateWithLifecycle()
    val enrichingLocalAudio by appViewModel.enrichingLocalAudio.collectAsStateWithLifecycle()
    val updateState by appViewModel.updateState.collectAsStateWithLifecycle()
    val shelfSongs by appViewModel.shelfSongs.collectAsStateWithLifecycle()
    val shelfLoading by appViewModel.shelfLoading.collectAsStateWithLifecycle()
    val authState by appViewModel.authState.collectAsStateWithLifecycle()
    val netEaseAuthState by appViewModel.netEaseAuthState.collectAsStateWithLifecycle()
    val useMockData by appViewModel.useMockData.collectAsStateWithLifecycle()
    val userSettings by appViewModel.userSettings.collectAsStateWithLifecycle()
    val lyricsState by appViewModel.lyricsState.collectAsStateWithLifecycle()
    val transcriptState by appViewModel.transcriptState.collectAsStateWithLifecycle()
    val lyricOffsetMs by appViewModel.lyricOffsetMs.collectAsStateWithLifecycle()
    val commentsState by appViewModel.commentsState.collectAsStateWithLifecycle()
    val eqPresets by appViewModel.equalizerPresets.collectAsStateWithLifecycle()
    val ownedPlaylists by appViewModel.ownedPlaylists.collectAsStateWithLifecycle()
    val likedOverrides by appViewModel.likedOverrides.collectAsStateWithLifecycle()
    val libraryVersion by appViewModel.libraryVersion.collectAsStateWithLifecycle()

    var showSplash by remember { mutableStateOf(true) }
    var fullPlayerOpen by remember { mutableStateOf(false) }
    var cdShelfOpen by remember { mutableStateOf(false) }
    var cdShelfOpenedByLandscape by remember { mutableStateOf(false) }
    var cdShelfSource by remember { mutableStateOf(0) }
    var miniCoverBounds by remember { mutableStateOf<Rect?>(null) }
    var playerDragFraction by remember { mutableFloatStateOf(0f) }
    var songSheetRequest by remember { mutableStateOf<SongSheetRequest?>(null) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showAudioFxSheet by remember { mutableStateOf(false) }
    var commentsSong by remember { mutableStateOf<Song?>(null) }
    var toastText by remember { mutableStateOf<String?>(null) }
    var themeReveal by remember { mutableStateOf<ThemeRevealRequest?>(null) }

    val rootView = LocalView.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    fun openCdShelf(source: Int = cdShelfSource, byLandscape: Boolean = false) {
        cdShelfSource = source
        cdShelfOpenedByLandscape = byLandscape
        cdShelfOpen = true
        appViewModel.loadCdShelfSource(source)
    }

    LaunchedEffect(Unit) {
        appViewModel.messages.collect { msg ->
            toastText = msg
            delay(2400)
            if (toastText == msg) toastText = null
        }
    }

    OnduneTheme(themeMode = uiPrefs.themeMode) {
        val palette = OnduneColors.current
        LaunchedEffect(palette.isDark, fullPlayerOpen, cdShelfOpen) {
            onDarkSystemBarsChange(palette.isDark || fullPlayerOpen || cdShelfOpen)
        }

        val navController = rememberNavController()
        val mainPagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
        val navScope = rememberCoroutineScope()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val isMainTab = currentRoute == "main_tabs" || currentRoute == null
        val hideDockForForm = currentRoute == "account" || currentRoute == "settings"

        // Auto-switch to wide 3D CD Shelf when rotating to landscape on Home (when FullPlayer is closed)
        LaunchedEffect(isLandscape, currentRoute, mainPagerState.currentPage, fullPlayerOpen) {
            if (isLandscape && !fullPlayerOpen && !cdShelfOpen && isMainTab && mainPagerState.currentPage == 0) {
                openCdShelf(source = if (playback.queue.size >= 4) 2 else 0, byLandscape = true)
            } else if (!isLandscape && cdShelfOpen && cdShelfOpenedByLandscape) {
                cdShelfOpen = false
                cdShelfOpenedByLandscape = false
            }
        }

        val hazeState = remember { HazeState() }
        val appBackdropHaze = remember { HazeState() }
        val atmosphere by rememberArtworkAtmosphere(playback.song?.coverUrl)

        val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val hasMiniPlayer = playback.song != null
        val showDock = !fullPlayerOpen && !hideDockForForm && (isMainTab || hasMiniPlayer)
        val contentBottomPadding = navBarInset + when {
            !showDock -> 32.dp
            hasMiniPlayer && isMainTab -> 144.dp
            else -> 88.dp
        }

        fun playOrExpand(list: List<Song>, index: Int, shuffle: Boolean = false) {
            val tapped = list.getOrNull(index)
            if (!shuffle && tapped != null && tapped.mid == playback.song?.mid) {
                if (!playback.isPlaying) appViewModel.togglePlayPause()
                fullPlayerOpen = true
            } else {
                appViewModel.playQueue(list, index, shuffle)
            }
        }

        fun navigateCollection(
            kind: CollectionKind,
            id: String,
            title: String,
            subtitle: String,
            coverUrl: String?,
            isOwned: Boolean,
            isCollected: Boolean,
        ) {
            val route = "collection/${kind.name}/${Uri.encode(id)}" +
                "?title=${Uri.encode(title)}" +
                "&subtitle=${Uri.encode(subtitle)}" +
                "&cover=${Uri.encode(coverUrl.orEmpty())}" +
                "&owned=$isOwned&collected=$isCollected"
            navController.navigate(route)
        }

        fun navigateArtist(mid: String) {
            navController.navigate("artist/${Uri.encode(mid)}")
        }

        fun tabOrder(route: String?): Int = MainTab.entries.indexOfFirst { it.route == route }

        val currentSong = playback.song
        val currentLiked = currentSong?.let { likedOverrides[it.mid] ?: it.isLiked } ?: false

        val effectivePlayerOpen = if (fullPlayerOpen && currentSong != null) (1f - playerDragFraction).coerceIn(0f, 1f) else 0f
        val backdropScale by animateFloatAsState(
            targetValue = 1f - effectivePlayerOpen * 0.06f,
            animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f),
            label = "backdropScale",
        )
        val backdropScrimAlpha by animateFloatAsState(
            targetValue = effectivePlayerOpen * 0.45f,
            animationSpec = tween(220),
            label = "backdropScrim",
        )

        CompositionLocalProvider(LocalAppHazeState provides appBackdropHaze) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = backdropScale
                        scaleY = backdropScale
                    }
            ) {
            // Pure architectural backdrop (0fps recomposition!) with subtle top atmospheric sheen
            AppAmbientMeshBackdrop(
                atmosphere = atmosphere,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = appBackdropHaze),
            )

            NavHost(
                navController = navController,
                startDestination = "main_tabs",
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState),
                enterTransition = {
                    slideInHorizontally(tween(340, easing = OnduneEasing.DrawerOut)) { (it * 0.24f).toInt() } +
                        scaleIn(tween(340, easing = OnduneEasing.DrawerOut), initialScale = 0.965f) +
                        fadeIn(tween(220, easing = OnduneEasing.ExpoOut))
                },
                exitTransition = {
                    slideOutHorizontally(tween(320, easing = OnduneEasing.DrawerOut)) { -(it * 0.08f).toInt() } +
                        scaleOut(tween(320, easing = OnduneEasing.DrawerOut), targetScale = 0.965f) +
                        fadeOut(tween(180))
                },
                popEnterTransition = {
                    slideInHorizontally(tween(300, easing = OnduneEasing.DrawerOut)) { -(it * 0.12f).toInt() } +
                        scaleIn(tween(300, easing = OnduneEasing.DrawerOut), initialScale = 0.965f) +
                        fadeIn(tween(220, easing = OnduneEasing.ExpoOut))
                },
                popExitTransition = {
                    slideOutHorizontally(tween(280, easing = OnduneEasing.ExpoOut)) { (it * 0.28f).toInt() } +
                        scaleOut(tween(280, easing = OnduneEasing.ExpoOut), targetScale = 0.965f) +
                        fadeOut(tween(180))
                },
            ) {
                composable("main_tabs") {
                    val homeVm: HomeViewModel = hiltViewModel()
                    val libraryVm: LibraryViewModel = hiltViewModel()
                    HorizontalPager(
                        state = mainPagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val pageOffset = ((mainPagerState.currentPage - page) + mainPagerState.currentPageOffsetFraction).absoluteValue
                                    val s = 1f - (pageOffset.coerceIn(0f, 1f) * 0.04f)
                                    scaleX = s
                                    scaleY = s
                                    alpha = 1f - (pageOffset.coerceIn(0f, 1f) * 0.16f)
                                },
                        ) {
                        if (page == 0) {
                            HomeScreen(
                                viewModel = homeVm,
                                authState = authState,
                                atmosphere = atmosphere,
                                currentSongMid = playback.song?.mid,
                                isPlaying = playback.isPlaying,
                                isSongLiked = { s -> likedOverrides[s.mid] ?: s.isLiked },
                                bottomPadding = contentBottomPadding,
                                onPlayOrExpand = { list, idx -> playOrExpand(list, idx) },
                                onToggleLike = appViewModel::toggleLike,
                                onSongMore = { song -> songSheetRequest = SongSheetRequest(song) },
                                onOpenCollection = ::navigateCollection,
                                onOpenBrowse = { navController.navigate("browse") },
                                onOpenCdShelf = { openCdShelf(source = if (playback.queue.size >= 4) 2 else 0, byLandscape = false) },
                                onOpenSearch = { navController.navigate("search") },
                                onOpenAccount = { navController.navigate("account") },
                                onMessage = appViewModel::emitMessage,
                                onToggleThemeWithReveal = { origin ->
                                    val snap = captureViewSnapshot(rootView)
                                    val next = if (palette.isDark) AppThemeMode.LIGHT else AppThemeMode.DARK
                                    themeReveal = ThemeRevealRequest(
                                        snapshot = snap,
                                        origin = origin,
                                        fallbackBackground = palette.background,
                                    )
                                    appViewModel.setThemeMode(next)
                                },
                            )
                        } else {
                            LibraryScreen(
                                viewModel = libraryVm,
                                authState = authState,
                                netEaseAuthState = netEaseAuthState,
                                atmosphere = atmosphere,
                                useMockData = useMockData,
                                libraryVersion = libraryVersion,
                                bottomPadding = contentBottomPadding,
                                onMessage = appViewModel::emitMessage,
                                onRefreshProfile = appViewModel::refreshAccountProfile,
                                onOpenCollection = ::navigateCollection,
                                onOpenArtist = ::navigateArtist,
                                onOpenDownloads = { navController.navigate("downloads") },
                                onOpenCdShelf = { openCdShelf(source = 1, byLandscape = false) },
                                onOpenAccount = { navController.navigate("account") },
                                onOpenSettings = { navController.navigate("settings") },
                            )
                        }
                        }
                    }
                }

                composable("browse") {
                    val vm: BrowseViewModel = hiltViewModel()
                    BrowseScreen(
                        viewModel = vm,
                        currentSongMid = playback.song?.mid,
                        isPlaying = playback.isPlaying,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onPlayQueue = { list, idx -> playOrExpand(list, idx) },
                        onSongMore = { song -> songSheetRequest = SongSheetRequest(song) },
                        onOpenCollection = ::navigateCollection,
                        onOpenArtist = ::navigateArtist,
                    )
                }

                composable("search") {
                    val vm: SearchViewModel = hiltViewModel()
                    SearchScreen(
                        viewModel = vm,
                        searchHistory = uiPrefs.searchHistory,
                        currentSongMid = playback.song?.mid,
                        isPlaying = playback.isPlaying,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onRecordSearch = appViewModel::recordSearchQuery,
                        onRemoveSearchHistory = appViewModel::removeSearchQuery,
                        onClearSearchHistory = appViewModel::clearSearchHistory,
                        onPlayQueue = { list, idx -> playOrExpand(list, idx) },
                        onSongMore = { song -> songSheetRequest = SongSheetRequest(song) },
                        onOpenCollection = ::navigateCollection,
                        onOpenArtist = ::navigateArtist,
                    )
                }

                composable(
                    route = "collection/{kind}/{id}?title={title}&subtitle={subtitle}&cover={cover}&owned={owned}&collected={collected}",
                    arguments = listOf(
                        navArgument("kind") { type = NavType.StringType },
                        navArgument("id") { type = NavType.StringType },
                        navArgument("title") { type = NavType.StringType; defaultValue = "" },
                        navArgument("subtitle") { type = NavType.StringType; defaultValue = "" },
                        navArgument("cover") { type = NavType.StringType; defaultValue = "" },
                        navArgument("owned") { type = NavType.BoolType; defaultValue = false },
                        navArgument("collected") { type = NavType.BoolType; defaultValue = false },
                    ),
                ) { entry ->
                    val kindName = entry.arguments?.getString("kind") ?: CollectionKind.PLAYLIST.name
                    val kind = runCatching { CollectionKind.valueOf(kindName) }.getOrDefault(CollectionKind.PLAYLIST)
                    val id = entry.arguments?.getString("id").orEmpty()
                    val title = entry.arguments?.getString("title").orEmpty()
                    val subtitle = entry.arguments?.getString("subtitle").orEmpty()
                    val cover = entry.arguments?.getString("cover")?.takeIf { it.isNotBlank() }
                    val owned = entry.arguments?.getBoolean("owned") ?: false
                    val collected = entry.arguments?.getBoolean("collected") ?: false
                    val vm: CollectionViewModel = hiltViewModel()
                    CollectionDetailScreen(
                        kind = kind,
                        id = id,
                        title = title,
                        subtitle = subtitle,
                        coverUrl = cover,
                        isOwned = owned,
                        isCollected = collected,
                        viewModel = vm,
                        currentSongMid = playback.song?.mid,
                        isPlaying = playback.isPlaying,
                        isSongLiked = { s -> likedOverrides[s.mid] ?: s.isLiked },
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onPlayOrExpand = { list, idx, shuffle -> playOrExpand(list, idx, shuffle) },
                        onResumeAt = { list, idx, seekMs -> appViewModel.playQueueAndSeek(list, idx, seekMs) },
                        onPlayNext = appViewModel::playNext,
                        onToggleLike = appViewModel::toggleLike,
                        onSongMore = { song, showRemove, onRemove ->
                            songSheetRequest = SongSheetRequest(song, showRemove, onRemove)
                        },
                        onOpenDownloads = { navController.navigate("downloads") },
                        onMessage = appViewModel::emitMessage,
                    )
                }

                composable(
                    route = "artist/{mid}",
                    arguments = listOf(navArgument("mid") { type = NavType.StringType }),
                ) { entry ->
                    val mid = entry.arguments?.getString("mid").orEmpty()
                    val vm: ArtistViewModel = hiltViewModel()
                    ArtistDetailScreen(
                        artistMid = mid,
                        viewModel = vm,
                        currentSongMid = playback.song?.mid,
                        isPlaying = playback.isPlaying,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onPlayOrExpand = { list, idx -> playOrExpand(list, idx) },
                        onSongMore = { song -> songSheetRequest = SongSheetRequest(song) },
                        onOpenAlbum = { albMid, albTitle, artistName, albCover ->
                            navigateCollection(CollectionKind.ALBUM, albMid, albTitle, artistName, albCover, false, false)
                        },
                    )
                }

                composable("downloads") {
                    val vm: DownloadsViewModel = hiltViewModel()
                    DownloadsScreen(
                        viewModel = vm,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable("account") {
                    val vm: AuthViewModel = hiltViewModel()
                    AccountScreen(
                        viewModel = vm,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onMessage = appViewModel::emitMessage,
                    )
                }

                composable("settings") {
                    SettingsScreen(
                        authState = authState,
                        netEaseAuthState = netEaseAuthState,
                        userSettings = userSettings,
                        uiPrefs = uiPrefs,
                        dspTelemetry = dspTelemetry,
                        streamCacheStats = streamCacheStats,
                        webDavConfig = webDavConfig,
                        backupBusy = backupBusy,
                        enrichingLocalAudio = enrichingLocalAudio,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onOpenAccount = { navController.navigate("account") },
                        onMessage = appViewModel::emitMessage,
                        onSetPreferredQuality = appViewModel::setPreferredQuality,
                        onSetRememberPlayback = appViewModel::setRememberPlayback,
                        onToggleLoudnessLeveling = appViewModel::setLoudnessLeveling,
                        onSetBluetoothLyricsEnabled = appViewModel::setBluetoothLyricsEnabled,
                        onSetStreamCacheLimitMb = appViewModel::setStreamCacheLimitMb,
                        onClearStreamCache = appViewModel::clearStreamCache,
                        onEnrichLocalAudio = appViewModel::enrichLocalAudio,
                        onBuildBackupJson = appViewModel::buildBackupJson,
                        onImportBackupJson = appViewModel::importBackupJson,
                        onSaveWebDavConfig = appViewModel::saveWebDavConfig,
                        onUploadWebDav = appViewModel::uploadBackupToWebDav,
                        onRestoreWebDav = appViewModel::restoreBackupFromWebDav,
                        onSetThemeMode = appViewModel::setThemeMode,
                        onSetMotionQuality = appViewModel::setMotionQuality,
                        onSetLyricAlign = appViewModel::setLyricAlign,
                        onSetLyricFontScale = appViewModel::setLyricFontScale,
                        onSetIconStyle = appViewModel::setIconStyle,
                        onSetDesktopLyricsEnabled = appViewModel::setDesktopLyricsEnabled,
                        onSetDesktopLyricsLocked = appViewModel::setDesktopLyricsLocked,
                        onSetDesktopLyricsDualLine = appViewModel::setDesktopLyricsDualLine,
                        onSetDesktopLyricsShowInApp = appViewModel::setDesktopLyricsShowInApp,
                        onSetDesktopLyricsStyle = appViewModel::setDesktopLyricsStyle,
                        onSetDesktopLyricsFontSp = appViewModel::setDesktopLyricsFontSp,
                        onPreviewDesktopLyrics = appViewModel::previewDesktopLyrics,
                        onCheckForUpdates = { appViewModel.checkForUpdates(silent = false) },
                    )
                }
            }

            // Clean 2-Tier Floating Architecture: Full-width MiniPlayer above sleek pill Nav Bar (zero overlap!)
            AnimatedVisibility(
                visible = showDock,
                enter = slideInVertically(tween(300, easing = OnduneEasing.ExpoOut)) { it / 2 } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(220, easing = OnduneEasing.ExpoOut)) { it / 2 } + fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hasMiniPlayer) {
                        FloatingMiniPlayer(
                            playback = playback,
                            positionMsFlow = appViewModel.positionMs,
                            atmosphere = atmosphere,
                            hazeState = hazeState,
                            isLiked = playback.song?.let { likedOverrides[it.mid] ?: it.isLiked } == true,
                            onExpand = { fullPlayerOpen = true },
                            onTogglePlayPause = appViewModel::togglePlayPause,
                            onSkipNext = appViewModel::skipNext,
                            onSkipPrevious = appViewModel::skipPrevious,
                            onToggleLike = { playback.song?.let { appViewModel.toggleLike(it) } },
                            onOpenAudioFx = { showAudioFxSheet = true },
                            onOpenQuality = { showQualitySheet = true },
                            onOpenCdShelf = { openCdShelf() },
                            onCoverBoundsChanged = { miniCoverBounds = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (isMainTab) {
                        FloatingPillNavBar(
                            selectedIndex = mainPagerState.currentPage,
                            hazeState = hazeState,
                            onSelect = { idx ->
                                navScope.launch {
                                    mainPagerState.animateScrollToPage(
                                        page = idx,
                                        animationSpec = OnduneSprings.TabSlide,
                                    )
                                }
                            },
                        )
                    }
                }
            }

            if (backdropScrimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = backdropScrimAlpha))
                )
            }
            }

            // 3D Transparent Acrylic CD Jewel-Case Shelf Overlay (Image 1)
            CdShelfOverlay(
                visible = cdShelfOpen && !fullPlayerOpen,
                songs = shelfSongs,
                loading = shelfLoading,
                currentSongMid = playback.song?.mid,
                isPlaying = playback.isPlaying,
                isSongLiked = { s -> likedOverrides[s.mid] ?: s.isLiked },
                selectedSource = cdShelfSource,
                onSelectSource = { src ->
                    cdShelfSource = src
                    appViewModel.loadCdShelfSource(src)
                },
                onPlaySongFromShelf = { list, idx, openPlayer ->
                    appViewModel.playQueue(list, idx, shuffleFirst = false)
                    if (openPlayer) {
                        cdShelfOpen = false
                        cdShelfOpenedByLandscape = false
                        fullPlayerOpen = true
                    }
                },
                onToggleLike = appViewModel::toggleLike,
                onOpenSearch = { navController.navigate("search") },
                onDismiss = {
                    cdShelfOpen = false
                    cdShelfOpenedByLandscape = false
                },
            )

            // Full-Screen Sole Signature Liquid-Filled Vinyl & Mechanical Tonearm Player (Image 2)
            FullPlayerOverlay(
                visible = fullPlayerOpen,
                playback = playback,
                positionMsFlow = appViewModel.positionMs,
                audioEnergyFlow = appViewModel.audioEnergy,
                audioReactiveMultiplier = uiPrefs.audioReactiveMode.multiplier,
                isLiked = currentLiked,
                atmosphere = atmosphere,
                miniCoverBounds = miniCoverBounds,
                lyricAlign = uiPrefs.lyricAlign,
                lyricFontScale = uiPrefs.lyricFontScale,
                motionQuality = uiPrefs.motionQuality,
                lyricsState = lyricsState,
                transcriptState = transcriptState,
                lyricOffsetMs = lyricOffsetMs,
                showTranslation = uiPrefs.showTranslation,
                showRomanization = uiPrefs.showRomanization,
                onDismiss = {
                    fullPlayerOpen = false
                    playerDragFraction = 0f
                },
                onOpenCdShelf = {
                    fullPlayerOpen = false
                    openCdShelf(source = if (playback.queue.size >= 4) 2 else 0, byLandscape = false)
                },
                onMessage = appViewModel::emitMessage,
                onTogglePlayPause = appViewModel::togglePlayPause,
                onSkipNext = appViewModel::skipNext,
                onSkipPrevious = appViewModel::skipPrevious,
                onSeekTo = appViewModel::seekTo,
                onSeekBy = appViewModel::seekBy,
                onToggleLike = { currentSong?.let(appViewModel::toggleLike) },
                onToggleShuffle = appViewModel::toggleShuffle,
                onCycleRepeat = appViewModel::cycleRepeatMode,
                onJumpToQueueIndex = appViewModel::jumpToQueueIndex,
                onMoveQueueItem = appViewModel::moveQueueItem,
                onRemoveQueueItem = appViewModel::removeQueueItem,
                onOpenQualitySheet = { showQualitySheet = true },
                onOpenAudioFxSheet = { showAudioFxSheet = true },
                onOpenCommentsSheet = {
                    currentSong?.let { song ->
                        commentsSong = song
                        appViewModel.loadComments(song)
                    }
                },
                onOpenMoreSheet = { song -> songSheetRequest = SongSheetRequest(song) },
                onNavigateArtist = ::navigateArtist,
                onToggleTranslation = { appViewModel.setShowTranslation(!uiPrefs.showTranslation) },
                onToggleRomanization = { appViewModel.setShowRomanization(!uiPrefs.showRomanization) },
                onCycleLyricAlign = {
                    val next = if (uiPrefs.lyricAlign == LyricAlignMode.START) LyricAlignMode.CENTER else LyricAlignMode.START
                    appViewModel.setLyricAlign(next)
                },
                onCycleLyricFontScale = {
                    val entries = LyricFontScale.entries
                    val next = entries[(entries.indexOf(uiPrefs.lyricFontScale) + 1) % entries.size]
                    appViewModel.setLyricFontScale(next)
                },
                onAdjustLyricOffset = appViewModel::adjustLyricOffset,
                onResetLyricOffset = appViewModel::resetLyricOffset,
                onRetryLyrics = appViewModel::reloadCurrentLyrics,
                onDragProgressChanged = { playerDragFraction = it },
            )

            // MusicOne-inspired Launch Splash Overlay
            if (showSplash) {
                OnduneSplashOverlay(
                    iconStyle = uiPrefs.iconStyle,
                    onFinished = { showSplash = false },
                )
            }

            // True Screen-Snapshot Circular Ripple Theme Reveal
            val reveal = themeReveal
            if (reveal != null) {
                ThemeRevealOverlay(
                    snapshot = reveal.snapshot,
                    origin = reveal.origin,
                    fallbackColor = reveal.fallbackBackground,
                    onFinished = { themeReveal = null },
                )
            }

            // Liquid Glass 2.0 Floating Refractive Toaster (swipe up to dismiss!)
            LiquidGlassToaster(
                message = toastText,
                onDismiss = { toastText = null },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 24.dp, end = 24.dp),
            )
        }

        // Global Modal Sheets
        val req = songSheetRequest
        if (req != null) {
            val isLiked = likedOverrides[req.song.mid] ?: req.song.isLiked
            SongActionSheet(
                song = req.song,
                isLiked = isLiked,
                ownedPlaylists = ownedPlaylists,
                showRemoveFromPlaylist = req.showRemove,
                onDismiss = { songSheetRequest = null },
                onPlayNext = { appViewModel.playNext(req.song) },
                onToggleLike = { appViewModel.toggleLike(req.song) },
                onAddToPlaylist = { pl -> appViewModel.addSongToPlaylist(pl, req.song) },
                onCreatePlaylistAndAdd = { title -> appViewModel.createPlaylistAndAdd(title, req.song) },
                onDownload = { quality -> appViewModel.enqueueDownload(req.song, quality) },
                onOpenComments = {
                    commentsSong = req.song
                    appViewModel.loadComments(req.song)
                },
                onGoToArtist = { mid ->
                    fullPlayerOpen = false
                    navigateArtist(mid)
                },
                onGoToAlbum = { mid, title, cover ->
                    fullPlayerOpen = false
                    navigateCollection(CollectionKind.ALBUM, mid, title, "", cover, false, false)
                },
                onRemoveFromPlaylist = req.onRemove,
            )
        }

        if (showQualitySheet && currentSong != null) {
            QualityPickerSheet(
                currentQuality = playback.quality,
                actualQuality = playback.actualQuality,
                availableQualities = currentSong.availableQualities,
                onSelect = appViewModel::setQuality,
                onDismiss = { showQualitySheet = false },
            )
        }

        if (showAudioFxSheet) {
            AudioFxSheet(
                playback = playback,
                presets = eqPresets,
                dspTelemetry = dspTelemetry,
                customEqGains = customEqGains,
                audioReactiveMode = uiPrefs.audioReactiveMode,
                onSelectSpeed = appViewModel::setSpeed,
                onSelectSleepTimer = appViewModel::setSleepTimer,
                onSelectEqualizer = appViewModel::setEqualizerPreset,
                onUpdateCustomEqGains = appViewModel::setCustomEqualizerGains,
                onSelectAutoEq = appViewModel::applyAutoEqProfile,
                onToggleDeviceEqMemory = appViewModel::setDeviceEqMemoryEnabled,
                onToggleLoudnessLeveling = appViewModel::setLoudnessLeveling,
                onSelectStereoWidth = appViewModel::setStereoWidth,
                onSelectBassBoostDb = appViewModel::setBassBoostDb,
                onToggleCrossfeed = appViewModel::setCrossfeedEnabled,
                onDspBypassPreview = appViewModel::setDspBypassPreview,
                onSelectCrossfadeSeconds = appViewModel::setCrossfadeSeconds,
                onToggleHeadphoneAutoResume = appViewModel::setHeadphoneAutoResume,
                onSelectAudioReactiveMode = appViewModel::setAudioReactiveMode,
                onToggleSkipSilence = appViewModel::setSkipSilence,
                onToggleSleepEndOfTrack = appViewModel::setSleepEndOfTrack,
                onSelectSleepEpisodes = appViewModel::setSleepAfterEpisodes,
                onDismiss = { showAudioFxSheet = false },
            )
        }

        val cSong = commentsSong
        if (cSong != null) {
            CommentsSheet(
                song = cSong,
                state = commentsState,
                onLoadMore = { appViewModel.loadMoreComments(cSong) },
                onRetry = { appViewModel.loadComments(cSong) },
                onDismiss = { commentsSong = null },
            )
        }

        // In-App Online Update Dialog
        AppUpdateDialog(
            state = updateState,
            onStartDownload = appViewModel::startUpdateDownload,
            onInstallReady = appViewModel::installReadyUpdate,
            onIgnoreVersion = appViewModel::ignoreUpdateVersion,
            onDismiss = appViewModel::dismissUpdateDialog,
        )
        }
    }
}

@Composable
private fun FloatingPillNavBar(
    selectedIndex: Int,
    hazeState: HazeState,
    onSelect: (Int) -> Unit,
) {
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    val pillShape = RoundedCornerShape(999.dp)
    val itemWidth = 104.dp
    val indicatorOffset by animateDpAsState(
        targetValue = if (selectedIndex == 0) 0.dp else itemWidth,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "navPillOffset",
    )

    LiquidGlassSurface(
        shape = pillShape,
        hazeState = hazeState,
        blurRadius = 22.dp,
        borderWidth = 0.7.dp,
        modifier = Modifier
            .height(50.dp)
            .shadow(
                elevation = 12.dp,
                shape = pillShape,
                ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.12f),
                spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.14f),
            ),
    ) {
        Box(modifier = Modifier.padding(4.dp)) {
            // Sliding tactile active capsule
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .height(42.dp)
                    .clip(pillShape)
                    .background(
                        if (palette.isDark) Color.White.copy(alpha = 0.14f)
                        else Color(0xFF121318),
                    ),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                MainTab.entries.forEachIndexed { idx, tab ->
                    val active = selectedIndex == idx
                    val tint by animateColorAsState(
                        targetValue = when {
                            active && palette.isDark -> Color.White
                            active -> Color.White
                            else -> palette.textSecondary
                        },
                        animationSpec = tween(180),
                        label = "navTabTint$idx",
                    )
                    Row(
                        modifier = Modifier
                            .width(itemWidth)
                            .height(42.dp)
                            .clip(pillShape)
                            .applePressable(pressedScale = 0.94f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(idx)
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = tint,
                        )
                    }
                }
            }
        }
    }
}
