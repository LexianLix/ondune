package app.ondune.music.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
import app.ondune.music.ui.graphics.rememberArtworkAtmosphere
import app.ondune.music.ui.player.AudioFxSheet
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
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.OnduneTheme
import app.ondune.music.ui.theme.applePressable
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.delay

private enum class MainTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("tab_home", "现在就听", Icons.Rounded.PlayCircle),
    BROWSE("tab_browse", "浏览", Icons.Rounded.Explore),
    LIBRARY("tab_library", "资料库", Icons.Rounded.LibraryMusic),
    SEARCH("tab_search", "搜索", Icons.Rounded.Search),
}

private data class SongSheetRequest(
    val song: Song,
    val showRemove: Boolean = false,
    val onRemove: (() -> Unit)? = null,
)

@Composable
fun OnduneApp(
    onDarkSystemBarsChange: (Boolean) -> Unit = {},
    appViewModel: OnduneAppViewModel = hiltViewModel(),
) {
    val uiPrefs by appViewModel.uiPrefs.collectAsStateWithLifecycle()
    val playback by appViewModel.playbackState.collectAsStateWithLifecycle()
    val positionMs by appViewModel.positionMs.collectAsStateWithLifecycle()
    val authState by appViewModel.authState.collectAsStateWithLifecycle()
    val useMockData by appViewModel.useMockData.collectAsStateWithLifecycle()
    val userSettings by appViewModel.userSettings.collectAsStateWithLifecycle()
    val lyricsState by appViewModel.lyricsState.collectAsStateWithLifecycle()
    val lyricOffsetMs by appViewModel.lyricOffsetMs.collectAsStateWithLifecycle()
    val commentsState by appViewModel.commentsState.collectAsStateWithLifecycle()
    val eqPresets by appViewModel.equalizerPresets.collectAsStateWithLifecycle()
    val ownedPlaylists by appViewModel.ownedPlaylists.collectAsStateWithLifecycle()
    val likedOverrides by appViewModel.likedOverrides.collectAsStateWithLifecycle()

    var fullPlayerOpen by remember { mutableStateOf(false) }
    var songSheetRequest by remember { mutableStateOf<SongSheetRequest?>(null) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showAudioFxSheet by remember { mutableStateOf(false) }
    var commentsSong by remember { mutableStateOf<Song?>(null) }
    var toastText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        appViewModel.messages.collect { msg ->
            toastText = msg
            delay(2400)
            if (toastText == msg) toastText = null
        }
    }

    OnduneTheme(themeMode = uiPrefs.themeMode) {
        val palette = OnduneColors.current
        LaunchedEffect(palette.isDark, fullPlayerOpen) {
            onDarkSystemBarsChange(palette.isDark || fullPlayerOpen)
        }

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val isMainTab = MainTab.entries.any { it.route == currentRoute }

        val hazeState = remember { HazeState() }
        val atmosphere by rememberArtworkAtmosphere(playback.song?.coverUrl)

        val hasMiniPlayer = playback.song != null
        val contentBottomPadding = when {
            isMainTab && hasMiniPlayer -> 166.dp
            isMainTab -> 104.dp
            hasMiniPlayer -> 106.dp
            else -> 36.dp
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

        val currentSong = playback.song
        val currentLiked = currentSong?.let { likedOverrides[it.mid] ?: it.isLiked } ?: false

        Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
            // Main Content Layer (Source for real-time Haze glass blur)
            NavHost(
                navController = navController,
                startDestination = MainTab.HOME.route,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState),
            ) {
                composable(MainTab.HOME.route) {
                    val vm: HomeViewModel = hiltViewModel()
                    HomeScreen(
                        viewModel = vm,
                        authState = authState,
                        useMockData = useMockData,
                        currentSongMid = playback.song?.mid,
                        isPlaying = playback.isPlaying,
                        bottomPadding = contentBottomPadding,
                        onPlayQueue = { list, idx -> appViewModel.playQueue(list, idx) },
                        onSongMore = { song -> songSheetRequest = SongSheetRequest(song) },
                        onOpenCollection = ::navigateCollection,
                        onOpenAccount = { navController.navigate("account") },
                        onOpenSettings = { navController.navigate("settings") },
                    )
                }

                composable(MainTab.BROWSE.route) {
                    val vm: BrowseViewModel = hiltViewModel()
                    BrowseScreen(
                        viewModel = vm,
                        currentSongMid = playback.song?.mid,
                        isPlaying = playback.isPlaying,
                        bottomPadding = contentBottomPadding,
                        onPlayQueue = { list, idx -> appViewModel.playQueue(list, idx) },
                        onSongMore = { song -> songSheetRequest = SongSheetRequest(song) },
                        onOpenCollection = ::navigateCollection,
                        onOpenArtist = ::navigateArtist,
                    )
                }

                composable(MainTab.LIBRARY.route) {
                    val vm: LibraryViewModel = hiltViewModel()
                    LibraryScreen(
                        viewModel = vm,
                        bottomPadding = contentBottomPadding,
                        onMessage = appViewModel::emitMessage,
                        onOpenCollection = ::navigateCollection,
                        onOpenArtist = ::navigateArtist,
                        onOpenDownloads = { navController.navigate("downloads") },
                        onOpenSettings = { navController.navigate("settings") },
                    )
                }

                composable(MainTab.SEARCH.route) {
                    val vm: SearchViewModel = hiltViewModel()
                    SearchScreen(
                        viewModel = vm,
                        currentSongMid = playback.song?.mid,
                        isPlaying = playback.isPlaying,
                        bottomPadding = contentBottomPadding,
                        onPlayQueue = { list, idx -> appViewModel.playQueue(list, idx) },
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
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onPlayQueue = { list, idx, shuffle -> appViewModel.playQueue(list, idx, shuffle) },
                        onSongMore = { song, showRemove, onRemove ->
                            songSheetRequest = SongSheetRequest(song, showRemove, onRemove)
                        },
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
                        onPlayQueue = { list, idx -> appViewModel.playQueue(list, idx) },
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
                        userSettings = userSettings,
                        useMockData = useMockData,
                        uiPrefs = uiPrefs,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onOpenAccount = { navController.navigate("account") },
                        onSetMockDataMode = appViewModel::setMockDataMode,
                        onSetPreferredQuality = appViewModel::setPreferredQuality,
                        onSetRememberPlayback = appViewModel::setRememberPlayback,
                        onSetThemeMode = appViewModel::setThemeMode,
                        onSetMotionQuality = appViewModel::setMotionQuality,
                        onSetIconStyle = appViewModel::setIconStyle,
                    )
                }
            }

            // Bottom Floating Glass Chrome (MiniPlayer + Apple-style Translucent Tab Bar)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                AnimatedVisibility(
                    visible = hasMiniPlayer && !fullPlayerOpen,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    FloatingMiniPlayer(
                        playback = playback,
                        positionMs = positionMs,
                        atmosphere = atmosphere,
                        hazeState = hazeState,
                        onExpand = { fullPlayerOpen = true },
                        onTogglePlayPause = appViewModel::togglePlayPause,
                        onSkipNext = appViewModel::skipNext,
                        onSkipPrevious = appViewModel::skipPrevious,
                        modifier = Modifier.padding(bottom = if (isMainTab) 8.dp else 12.dp),
                    )
                }

                AnimatedVisibility(
                    visible = isMainTab && !fullPlayerOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    FrostedBottomTabBar(
                        currentRoute = currentRoute,
                        hazeState = hazeState,
                        onSelectTab = { tab ->
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
            }

            // Full-Screen Immersive Apple Music Player Overlay
            FullPlayerOverlay(
                visible = fullPlayerOpen,
                playback = playback,
                positionMs = positionMs,
                isLiked = currentLiked,
                atmosphere = atmosphere,
                motionQuality = uiPrefs.motionQuality,
                lyricsState = lyricsState,
                lyricOffsetMs = lyricOffsetMs,
                showTranslation = uiPrefs.showTranslation,
                showRomanization = uiPrefs.showRomanization,
                onDismiss = { fullPlayerOpen = false },
                onTogglePlayPause = appViewModel::togglePlayPause,
                onSkipNext = appViewModel::skipNext,
                onSkipPrevious = appViewModel::skipPrevious,
                onSeekTo = appViewModel::seekTo,
                onToggleLike = { currentSong?.let(appViewModel::toggleLike) },
                onToggleShuffle = appViewModel::toggleShuffle,
                onCycleRepeat = appViewModel::cycleRepeatMode,
                onJumpToQueueIndex = { idx -> appViewModel.playQueue(playback.queue, idx) },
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
                onAdjustLyricOffset = appViewModel::adjustLyricOffset,
                onResetLyricOffset = appViewModel::resetLyricOffset,
                onRetryLyrics = appViewModel::reloadCurrentLyrics,
            )

            // Floating Glass Toast Banner at top
            AnimatedVisibility(
                visible = toastText != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 24.dp, end = 24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .shadow(14.dp, RoundedCornerShape(22.dp))
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xE01C1C26))
                        .border(0.6.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = toastText.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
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
                availableQualities = currentSong.availableQualities,
                onSelect = appViewModel::setQuality,
                onDismiss = { showQualitySheet = false },
            )
        }

        if (showAudioFxSheet) {
            AudioFxSheet(
                playback = playback,
                presets = eqPresets,
                onSelectSpeed = appViewModel::setSpeed,
                onSelectSleepTimer = appViewModel::setSleepTimer,
                onSelectEqualizer = appViewModel::setEqualizerPreset,
                onDismiss = { showAudioFxSheet = false },
            )
        }

        val cSong = commentsSong
        if (cSong != null) {
            CommentsSheet(
                song = cSong,
                state = commentsState,
                onLoadMore = { appViewModel.loadMoreComments(cSong) },
                onDismiss = { commentsSong = null },
            )
        }
    }
}

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun FrostedBottomTabBar(
    currentRoute: String?,
    hazeState: HazeState,
    onSelectTab: (MainTab) -> Unit,
) {
    val palette = OnduneColors.current
    val shape = RoundedCornerShape(24.dp)
    val style = if (palette.isDark) HazeMaterials.thin(palette.glassSurface) else HazeMaterials.ultraThin(palette.glassSurface)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
            .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f))
            .clip(shape)
            .hazeEffect(state = hazeState, style = style)
            .background(palette.glassSurface.copy(alpha = if (palette.isDark) 0.70f else 0.80f))
            .border(0.7.dp, palette.glassBorder, shape)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MainTab.entries.forEach { tab ->
            val selected = tab.route == currentRoute
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .applePressable(pressedScale = 0.90f) { onSelectTab(tab) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (selected) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(23.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) palette.accent else palette.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}
