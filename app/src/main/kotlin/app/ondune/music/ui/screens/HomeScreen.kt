package app.ondune.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import app.ondune.music.ui.theme.OnduneEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.layout.ContentScale
import app.ondune.music.ui.graphics.SwipeableActionTrackRow
import app.ondune.music.ui.graphics.VoiceMatrixIndicator
import app.ondune.music.ui.graphics.liquidLensRefract
import app.ondune.music.ui.graphics.LiquidGlassCircleButton
import app.ondune.music.ui.graphics.LiquidGlassSurface
import app.ondune.music.ui.graphics.LiquidGlassTabs
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.core.model.Album
import app.ondune.music.core.model.AuthState
import app.ondune.music.core.model.Chart
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.AnimatedEqualizerBars
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.graphics.EditorialSectionHeader
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.ShimmerBox
import app.ondune.music.ui.graphics.SongListRow
import app.ondune.music.ui.graphics.SquareCoverCard
import app.ondune.music.ui.state.CollectionKind
import app.ondune.music.ui.state.HomeViewModel
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.OnduneSprings
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    authState: AuthState,
    atmosphere: ArtworkAtmosphere,
    currentSongMid: String?,
    isPlaying: Boolean,
    isSongLiked: (Song) -> Boolean,
    bottomPadding: Dp,
    onPlayOrExpand: (List<Song>, Int) -> Unit,
    onToggleLike: (Song) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenCollection: (CollectionKind, String, String, String, String?, Boolean, Boolean) -> Unit,
    onOpenBrowse: () -> Unit,
    onOpenCdShelf: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAccount: () -> Unit,
    onMessage: (String) -> Unit = {},
    onToggleThemeWithReveal: (Offset) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val podcastFeeds by viewModel.podcastFeeds.collectAsStateWithLifecycle()
    val audiobookProgress by viewModel.audiobookProgress.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    val scope = rememberCoroutineScope()
    val refreshSpin = remember { Animatable(0f) }
    var themeBtnCenter by remember { mutableStateOf(Offset.Zero) }
    val activeChannel = state.activeChannel // 0 = 音乐, 1 = 播客, 2 = 听书 (persisted in ViewModel!)
    val dayOfMonth = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH).toString() }
    val timeGreeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..10 -> "早上好"
            in 11..13 -> "中午好"
            in 14..17 -> "下午好"
            in 18..22 -> "晚上好"
            else -> "夜深了"
        }
    }
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val quickPickColWidth = (screenWidthDp - 64).coerceIn(268, 340).dp
    val signedIn = authState as? AuthState.SignedIn

    // 3-Channel Spatial Color World: Music (Cover Aurora) / Podcast (Deep Violet) / Audiobook (Warm Amber Lamp)
    val channelTargetAccent = when (activeChannel) {
        1 -> Color(0xFFA855F7)
        2 -> Color(0xFFF59E0B)
        else -> atmosphere.accent
    }
    val ambientAccent by animateColorAsState(channelTargetAccent, tween(700), label = "homeAmb2")
    val listState = rememberLazyListState()
    val heroScrollPx by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else 600f
        }
    }

    val shouldLoadMore by remember(state.discoveryNextPage, state.loadingMoreDiscovery, state.loading) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 4 && lastVisible >= total - 3 && state.discoveryNextPage != null && !state.loadingMoreDiscovery && !state.loading
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMoreDiscovery()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Whisper-quiet 3-Channel Spatial Header Halo (never stains the page body!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ambientAccent.copy(alpha = if (palette.isDark) 0.12f else 0.055f),
                            Color.Transparent,
                        )
                    )
                ),
        )

        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.load(isRefresh = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (state.refreshing) {
                    item("voice_matrix_refresh") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VoiceMatrixIndicator(color = ambientAccent, size = 20.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "正在同步声场…",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }
            // Liquid Glass 2.0 Uniform 40dp Header: Traveling Lens GlassTabs (音乐 / 播客 / 听书) + 2 Action Orbs
            item("home_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassTabs(
                        tabs = listOf("音乐", "播客", "听书"),
                        selectedIndex = activeChannel,
                        onSelect = viewModel::selectChannel,
                        height = 40.dp,
                        accentColor = when (activeChannel) {
                            1 -> Color(0xFFA855F7)
                            2 -> Color(0xFFF97316)
                            else -> palette.accent
                        },
                        modifier = Modifier.weight(1f),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiquidGlassCircleButton(
                            onClick = onOpenCdShelf,
                            size = 40.dp,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = "3D 唱片架",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        LiquidGlassCircleButton(
                            onClick = onOpenSearch,
                            size = 40.dp,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "搜索",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }

            if (activeChannel == 1 || activeChannel == 2) {
                item("channel_animated_stage") {
                    AnimatedContent(
                        targetState = activeChannel,
                        transitionSpec = {
                            val dir = if (targetState > initialState) 1 else -1
                            (slideInHorizontally(tween(280, easing = OnduneEasing.DrawerOut)) { (it * 0.18f * dir).toInt() } +
                                scaleIn(tween(280, easing = OnduneEasing.ExpoOut), initialScale = 0.975f) +
                                fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(220, easing = OnduneEasing.ExpoOut)) { (-it * 0.12f * dir).toInt() } +
                                    fadeOut(tween(150)))
                        },
                        label = "homeChannelMorph",
                    ) { ch ->
                        if (ch == 1) {
                            PodcastChannelSection(
                                state = state,
                                feeds = podcastFeeds,
                                currentSongMid = currentSongMid,
                                isPlaying = isPlaying,
                                onSubscribeUrl = { url -> viewModel.subscribePodcast(url, onMessage) },
                                onRefreshFeed = { fid -> viewModel.refreshPodcast(fid, onMessage) },
                                onUnsubscribeFeed = { fid, t -> viewModel.unsubscribePodcast(fid, t, onMessage) },
                                onImportOpml = { xml -> viewModel.importOpml(xml, onMessage) },
                                onExportOpml = viewModel::exportOpml,
                                onSearchDirectory = { q -> viewModel.searchPodcasts(q, onMessage) },
                                onPlayEpisodes = onPlayOrExpand,
                                onSongMore = onSongMore,
                                onOpenFeed = { feed ->
                                    onOpenCollection(
                                        CollectionKind.PODCAST,
                                        feed.id,
                                        feed.title,
                                        feed.author.ifBlank { "${feed.episodes.size} 集" },
                                        feed.coverUrl,
                                        false,
                                        false,
                                    )
                                },
                                onMessage = onMessage,
                            )
                        } else {
                            AudiobookChannelSection(
                                state = state,
                                feeds = podcastFeeds,
                                progressMap = audiobookProgress,
                                onEnsureHotLoaded = { viewModel.loadXimalayaHotIfNeeded(force = false) },
                                onSelectGenre = viewModel::selectXimalayaGenre,
                                onSearchXimalaya = { q -> viewModel.searchXimalaya(q, onMessage) },
                                onOpenAlbumPreview = { item ->
                                    val normId = if (item.id.startsWith("xm_")) item.id else "xm_${item.feedUrl}"
                                    onOpenCollection(
                                        CollectionKind.AUDIOBOOK,
                                        normId,
                                        item.title,
                                        item.author,
                                        item.coverUrl,
                                        false,
                                        false,
                                    )
                                },
                                onToggleBookshelf = { item ->
                                    viewModel.toggleBookshelfItem(item, onMessage)
                                },
                                onOpenFeed = { feed ->
                                    onOpenCollection(
                                        CollectionKind.AUDIOBOOK,
                                        feed.id,
                                        feed.title,
                                        feed.author.ifBlank { "${feed.episodes.size} 集" },
                                        feed.coverUrl,
                                        false,
                                        false,
                                    )
                                },
                                onRefreshFeed = { fid -> viewModel.refreshPodcast(fid, onMessage) },
                                onUnsubscribeFeed = { fid, t -> viewModel.unsubscribePodcast(fid, t, onMessage) },
                                onOpenAccount = onOpenAccount,
                            )
                        }
                    }
                }
            } else if (state.loading) {
                item("home_skeleton") { HomeLoadingSkeleton() }
            } else if (state.error != null && state.feed.daily.isEmpty() && state.feed.featured.isEmpty() && state.feed.newSongs.isEmpty()) {
                item("home_error") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(state.error.orEmpty(), color = palette.textSecondary)
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = { viewModel.load(true) }) {
                            Text("重新加载", color = palette.accent)
                        }
                    }
                }
            } else {
                val feed = state.feed
                val dailyOrNew = feed.daily.ifEmpty { feed.newSongs.take(30) }
                val heroLeadMid = dailyOrNew.firstOrNull()?.mid
                // Deduplicate Hero cover vs Daily card vs "为你推荐" so the same album cover NEVER repeats 3x on screen!
                val dailyCardCover = dailyOrNew.firstOrNull { it.mid != heroLeadMid && !it.coverUrl.isNullOrBlank() }?.coverUrl
                    ?: feed.newAlbums.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
                    ?: dailyOrNew.firstOrNull()?.coverUrl
                val rawPool = (feed.radar + dailyOrNew.drop(1) + feed.newSongs + dailyOrNew.take(1))
                    .distinctBy { it.mid }
                val radarOrFallback = rawPool.take(18)

                // Full-Bleed Editorial Magazine Hero Carousel (Parallax Stretch + AGSL Liquid Glass Overlay)
                item("home_editorial_hero_stage") {
                    EditorialHomeHeroCarousel(
                        timeGreeting = timeGreeting,
                        dayOfMonth = dayOfMonth,
                        dailySongs = dailyOrNew,
                        featuredPlaylists = feed.featured,
                        radarSongs = radarOrFallback,
                        scrollPx = heroScrollPx,
                        accentColor = ambientAccent,
                        onPlaySongs = { list, idx -> onPlayOrExpand(list, idx) },
                        onOpenDaily = {
                            onOpenCollection(
                                if (feed.daily.isNotEmpty()) CollectionKind.DAILY else CollectionKind.NEW_SONGS,
                                if (feed.daily.isNotEmpty()) "daily" else "new_songs",
                                "每日推荐",
                                "",
                                dailyOrNew.firstOrNull()?.coverUrl,
                                false,
                                false,
                            )
                        },
                        onOpenPlaylist = { pl ->
                            onOpenCollection(
                                CollectionKind.PLAYLIST,
                                pl.id,
                                pl.title,
                                pl.description,
                                pl.coverUrl,
                                false,
                                false,
                            )
                        },
                    )
                }

                // Clean 2-Card Editorial Hero: 每日推荐 + 猜你喜欢 (zero duplicate shortcut strips!)
                item("home_hero_cards") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .height(176.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DailyRecommendationCard(
                            dayOfMonth = dayOfMonth,
                            count = dailyOrNew.size,
                            subtitleText = "每日 ${dailyOrNew.size.coerceAtLeast(20)} 首精选",
                            coverUrl = dailyCardCover,
                            onClick = {
                                if (feed.daily.isNotEmpty()) {
                                    onOpenCollection(
                                        CollectionKind.DAILY,
                                        "daily",
                                        "每日推荐",
                                        "",
                                        feed.daily.firstOrNull()?.coverUrl,
                                        false,
                                        false,
                                    )
                                } else {
                                    onOpenCollection(
                                        CollectionKind.NEW_SONGS,
                                        "new_songs",
                                        "每日推荐",
                                        "",
                                        dailyOrNew.firstOrNull()?.coverUrl,
                                        false,
                                        false,
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxSize(),
                        )

                        GuessYouLikeCard(
                            onClick = {
                                if (radarOrFallback.isNotEmpty()) onPlayOrExpand(radarOrFallback, 0)
                            },
                            onMoreClick = {
                                if (feed.radar.isNotEmpty()) {
                                    onOpenCollection(
                                        CollectionKind.RADAR,
                                        "radar",
                                        "猜你喜欢",
                                        "",
                                        feed.radar.firstOrNull()?.coverUrl,
                                        false,
                                        false,
                                    )
                                } else {
                                    onOpenCollection(
                                        CollectionKind.NEW_SONGS,
                                        "new_songs",
                                        "猜你喜欢",
                                        "",
                                        radarOrFallback.firstOrNull()?.coverUrl,
                                        false,
                                        false,
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                        )
                    }
                }

                // Clean 3-row Quick Picks
                if (radarOrFallback.isNotEmpty()) {
                    item("home_quick_picks") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            EditorialSectionHeader(title = "为你推荐")

                            val columns = radarOrFallback.take(18).chunked(3)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                items(columns.size) { colIdx ->
                                    val chunk = columns[colIdx]
                                    Column(
                                        modifier = Modifier.width(quickPickColWidth),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        chunk.forEachIndexed { rowIdx, song ->
                                            val globalIdx = colIdx * 3 + rowIdx
                                            MusicOneQuickSongRow(
                                                song = song,
                                                isCurrent = song.mid == currentSongMid,
                                                isPlaying = isPlaying,
                                                isLiked = isSongLiked(song),
                                                onClick = { onPlayOrExpand(radarOrFallback, globalIdx) },
                                                onToggleLike = { onToggleLike(song) },
                                                onMore = { onSongMore(song) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Featured Playlists
                if (feed.featured.isNotEmpty()) {
                    item("home_featured") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            EditorialSectionHeader(
                                title = "精选歌单",
                                actionLabel = "全部",
                                onActionClick = onOpenBrowse,
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(feed.featured, key = { it.id }) { playlist: Playlist ->
                                    SquareCoverCard(
                                        title = playlist.title,
                                        subtitle = null,
                                        coverUrl = playlist.coverUrl,
                                        size = 152.dp,
                                        onClick = {
                                            onOpenCollection(
                                                CollectionKind.PLAYLIST,
                                                playlist.id,
                                                playlist.title,
                                                playlist.description,
                                                playlist.coverUrl,
                                                playlist.isOwned,
                                                playlist.isCollected,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Official Charts
                if (feed.charts.isNotEmpty()) {
                    item("home_charts") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            EditorialSectionHeader(
                                title = "排行榜",
                                actionLabel = "全部",
                                onActionClick = onOpenBrowse,
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(feed.charts, key = { it.id }) { chart: Chart ->
                                    SquareCoverCard(
                                        title = chart.title,
                                        subtitle = null,
                                        coverUrl = chart.coverUrl,
                                        size = 144.dp,
                                        onClick = {
                                            onOpenCollection(
                                                CollectionKind.CHART,
                                                chart.id,
                                                chart.title,
                                                "",
                                                chart.coverUrl,
                                                false,
                                                false,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // New Albums
                if (feed.newAlbums.isNotEmpty()) {
                    item("home_albums") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            EditorialSectionHeader(title = "新碟上架")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(feed.newAlbums, key = { it.mid }) { album: Album ->
                                    SquareCoverCard(
                                        title = album.title,
                                        subtitle = album.artists.joinToString(" / ") { it.name },
                                        coverUrl = album.coverUrl,
                                        size = 152.dp,
                                        onClick = {
                                            onOpenCollection(
                                                CollectionKind.ALBUM,
                                                album.mid,
                                                album.title,
                                                album.artists.joinToString(" / ") { it.name },
                                                album.coverUrl,
                                                false,
                                                false,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // New Songs vertical shelf (gives Home deep, rich vertical scroll!)
                if (feed.newSongs.isNotEmpty()) {
                    item("home_new_songs_header") {
                        EditorialSectionHeader(
                            title = "新歌速递",
                            actionLabel = "全部",
                            onActionClick = {
                                onOpenCollection(
                                    CollectionKind.NEW_SONGS,
                                    "new_songs",
                                    "新歌速递",
                                    "最新上架单曲",
                                    feed.newSongs.firstOrNull()?.coverUrl,
                                    false,
                                    false,
                                )
                            },
                        )
                    }
                    items(feed.newSongs.take(8).withIndex().toList(), key = { "ns_${it.value.mid}_${it.index}" }) { (idx, song) ->
                        SongListRow(
                            song = song,
                            isCurrent = song.mid == currentSongMid,
                            isPlaying = isPlaying,
                            onClick = { onPlayOrExpand(feed.newSongs, idx) },
                            onMoreClick = { onSongMore(song) },
                        )
                    }
                }

                // Infinite-Scroll Discovery Feed
                if (state.discoveryPlaylists.isNotEmpty()) {
                    item("home_infinite_header") {
                        EditorialSectionHeader(
                            title = "更多发现",
                            actionLabel = "全部",
                            onActionClick = onOpenBrowse,
                        )
                    }
                    val discoveryRows = state.discoveryPlaylists.chunked(2)
                    items(discoveryRows.withIndex().toList(), key = { "disc_row_${it.index}_${it.value.first().id}" }) { (rowIdx, pair) ->
                        val leftHeavy = rowIdx % 2 == 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            pair.forEachIndexed { colIdx, playlist ->
                                val isTallCard = (leftHeavy && colIdx == 0) || (!leftHeavy && colIdx == 1)
                                val topStagger = if (!isTallCard) 16.dp else 0.dp
                                val cardWeight = if (isTallCard) 1.12f else 0.90f
                                val coverRatio = if (isTallCard) 0.88f else 1.06f
                                LiquidGlassSurface(
                                    shape = RoundedCornerShape(if (isTallCard) 24.dp else 20.dp),
                                    modifier = Modifier
                                        .weight(cardWeight)
                                        .padding(top = topStagger)
                                        .applePressable(pressedScale = 0.96f) {
                                            onOpenCollection(
                                                CollectionKind.PLAYLIST,
                                                playlist.id,
                                                playlist.title,
                                                playlist.description.ifBlank { "${playlist.trackCount} 首歌曲" },
                                                playlist.coverUrl,
                                                false,
                                                false,
                                            )
                                        },
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        OnduneArtwork(
                                            url = playlist.coverUrl,
                                            contentDescription = playlist.title,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth().aspectRatio(coverRatio),
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = playlist.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 2.dp),
                                        )
                                        Spacer(Modifier.height(2.dp))
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(0.90f))
                        }
                    }
                    if (state.loadingMoreDiscovery || state.discoveryNextPage != null) {
                        item("home_infinite_footer") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.loadingMoreDiscovery) {
                                    VoiceMatrixIndicator(
                                        color = palette.accent,
                                        size = 24.dp,
                                    )
                                } else {
                                    TextButton(onClick = { viewModel.loadMoreDiscovery() }) {
                                        Text("加载更多歌单", color = palette.accent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

private data class EditorialHeroSlide(
    val kicker: String,
    val title: String,
    val subtitle: String,
    val coverUrl: String?,
    val tint: Color,
    val onPrimaryPlay: () -> Unit,
    val onOpen: () -> Unit,
)

/**
 * Editorial Magazine Hero Carousel for HomeScreen:
 * Full-bleed cover spotlight + AGSL bottom liquid glass overlay + scroll-linked parallax + quick play.
 */
@Composable
private fun EditorialHomeHeroCarousel(
    timeGreeting: String,
    dayOfMonth: String,
    dailySongs: List<Song>,
    featuredPlaylists: List<Playlist>,
    radarSongs: List<Song>,
    scrollPx: Float,
    accentColor: Color,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onOpenDaily: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
) {
    val slides = remember(timeGreeting, dayOfMonth, dailySongs, featuredPlaylists, radarSongs, accentColor) {
        buildList {
            if (dailySongs.isNotEmpty()) {
                add(
                    EditorialHeroSlide(
                        kicker = "$timeGreeting · ${dayOfMonth} 日专属声场",
                        title = dailySongs.first().title,
                        subtitle = "${dailySongs.first().artistLine} · 等 ${dailySongs.size} 首每日精选",
                        coverUrl = dailySongs.first().coverUrl,
                        tint = accentColor,
                        onPrimaryPlay = { onPlaySongs(dailySongs, 0) },
                        onOpen = onOpenDaily,
                    )
                )
            }
            featuredPlaylists.firstOrNull()?.let { pl ->
                add(
                    EditorialHeroSlide(
                        kicker = "EDITOR'S PICK · 甄选歌单",
                        title = pl.title,
                        subtitle = pl.description.ifBlank { "编辑精选沉浸歌单" },
                        coverUrl = pl.coverUrl,
                        tint = Color(0xFF8B5CF6),
                        onPrimaryPlay = { onOpenPlaylist(pl) },
                        onOpen = { onOpenPlaylist(pl) },
                    )
                )
            }
            if (radarSongs.size >= 2) {
                val pick = radarSongs[1]
                add(
                    EditorialHeroSlide(
                        kicker = "RADAR · 私人雷达发现",
                        title = pick.title,
                        subtitle = "${pick.artistLine} · 猜你会喜欢的旋律",
                        coverUrl = pick.coverUrl,
                        tint = Color(0xFF0EA5E9),
                        onPrimaryPlay = { onPlaySongs(radarSongs, 1) },
                        onOpen = { onPlaySongs(radarSongs, 1) },
                    )
                )
            }
        }
    }
    if (slides.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val shape = RoundedCornerShape(30.dp)
    val parallaxScale = (1f + (1f - (scrollPx / 420f).coerceIn(0f, 1f)) * 0.03f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(224.dp),
        ) { page ->
            val slide = slides[page]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(18.dp, shape, ambientColor = slide.tint.copy(alpha = 0.35f))
                    .clip(shape)
                    .background(Color(0xFF0E1017))
                    .applePressable(pressedScale = 0.97f, onClick = slide.onOpen),
            ) {
                OnduneArtwork(
                    url = slide.coverUrl,
                    contentDescription = slide.title,
                    shape = shape,
                    borderWidth = 0.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = parallaxScale
                            scaleY = parallaxScale
                            translationY = scrollPx * 0.14f
                        },
                )
                // Atmospheric bottom vignette for high-contrast editorial typography
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.14f),
                                0.45f to Color.Black.copy(alpha = 0.22f),
                                1.0f to Color(0xE80A0C12),
                            )
                        )
                        .border(
                            width = 0.9.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.48f),
                                    slide.tint.copy(alpha = 0.28f),
                                    Color.White.copy(alpha = 0.16f),
                                )
                            ),
                            shape = shape,
                        ),
                )

                // Top-left frosted editorial kicker pill
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.38f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = slide.kicker,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp,
                        ),
                        color = Color.White.copy(alpha = 0.94f),
                    )
                }

                // Bottom frosted glass bar with title + instant circular play pill
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(14.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = slide.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = slide.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.76f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .applePressable(pressedScale = 0.88f, onClick = slide.onPrimaryPlay),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "立即播放",
                            tint = Color(0xFF101218),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }

        // Minimal pill page indicator dots
        if (slides.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(slides.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .width(if (active) 20.dp else 6.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(if (active) accentColor else accentColor.copy(alpha = 0.24f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyRecommendationCard(
    dayOfMonth: String,
    count: Int,
    subtitleText: String,
    coverUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .shadow(12.dp, shape, ambientColor = Color.Black.copy(alpha = 0.22f))
            .clip(shape)
            .background(Color(0xFF101218))
            .applePressable(pressedScale = 0.96f, onClick = onClick),
    ) {
        OnduneArtwork(
            url = coverUrl,
            contentDescription = "每日推荐",
            shape = shape,
            borderWidth = 0.dp,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.14f),
                        0.55f to Color.Black.copy(alpha = 0.28f),
                        1.0f to Color.Black.copy(alpha = 0.85f),
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = dayOfMonth,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFF0E3A2F),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(22.dp),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
        ) {
            Text(
                text = "每日推荐",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold),
                color = Color.White,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (count > 0) subtitleText else "今日精选歌单",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomeFloatingGlassChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val palette = OnduneColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        accentTint = tint,
        modifier = Modifier.applePressable(pressedScale = 0.93f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HomeQuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        accentTint = tint,
        modifier = modifier.applePressable(pressedScale = 0.92f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = if (palette.isDark) 0.24f else 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                color = palette.textPrimary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GuessYouLikeCard(
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Sleek Teenage-Engineering / Braun Matte Graphite "私人漫游 FM" Hardware Card (zero clashing green block!)
    val shape = RoundedCornerShape(20.dp)
    val accent = OnduneColors.current.accent
    val waveTransition = rememberInfiniteTransition(label = "radarWave")
    val wavePhaseState = waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    Box(
        modifier = modifier
            .shadow(12.dp, shape, ambientColor = Color.Black.copy(alpha = 0.26f))
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1E2029), Color(0xFF13151C), Color(0xFF0C0E14))
                )
            )
            .border(0.7.dp, Color.White.copy(alpha = 0.12f), shape)
            .applePressable(pressedScale = 0.96f, onClick = onClick),
    ) {
        // Living precision hardware spectrum bars (read in DrawScope: 0 recompositions!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val phase = wavePhaseState.value
            val baseHeights = listOf(0.32f, 0.56f, 0.82f, 0.62f, 0.44f, 0.70f, 0.38f)
            val barW = size.width * 0.055f
            val gap = size.width * 0.036f
            val totalW = baseHeights.size * barW + (baseHeights.size - 1) * gap
            val startX = size.width - totalW - size.width * 0.10f
            val centerY = size.height * 0.48f
            baseHeights.forEachIndexed { idx, frac ->
                val pulse = 0.72f + 0.34f * sin(phase + idx * 0.85f)
                val h = size.height * 0.30f * frac * pulse
                val x = startX + idx * (barW + gap)
                drawRoundRect(
                    color = if (idx == 2 || idx == 5) accent.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.22f + idx * 0.04f),
                    topLeft = Offset(x, centerY - h / 2f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp)
                .size(34.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF121318), modifier = Modifier.size(20.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent.copy(alpha = 0.20f))
                    .border(0.6.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "FM · 漫游",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .applePressable(pressedScale = 0.86f, onClick = onMoreClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "查看列表",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
        ) {
            Text(
                text = "私人漫游",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold),
                color = Color.White,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "无限相似声场",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
private fun MusicOneQuickSongRow(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    onMore: () -> Unit,
) {
    val palette = OnduneColors.current
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.15f else 1.0f,
        animationSpec = OnduneSprings.Bouncy,
        label = "quickHeart",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .applePressable(pressedScale = 0.98f, onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(54.dp)) {
            OnduneArtwork(
                url = song.coverUrl,
                contentDescription = song.title,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxSize(),
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.42f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedEqualizerBars(isPlaying = isPlaying, color = Color.White)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isCurrent) palette.accent else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.artistLine,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .applePressable(pressedScale = 0.82f, onClick = onToggleLike),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isLiked) "取消喜欢" else "喜欢",
                tint = if (isLiked) palette.accent else palette.textSecondary.copy(alpha = 0.72f),
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        scaleX = heartScale
                        scaleY = heartScale
                    },
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .applePressable(pressedScale = 0.86f, onClick = onMore),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "更多",
                tint = palette.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun HomeShortcutPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        accentTint = accent,
        blurRadius = 16.dp,
        borderWidth = 0.75.dp,
        modifier = modifier.applePressable(pressedScale = 0.93f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomeLoadingSkeleton() {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ShimmerBox(Modifier.weight(1f).aspectRatio(0.84f).clip(RoundedCornerShape(24.dp)))
            ShimmerBox(Modifier.weight(1f).aspectRatio(0.84f).clip(RoundedCornerShape(24.dp)))
        }
        repeat(4) {
            ShimmerBox(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)))
        }
    }
}

@Composable
private fun HomeUpcomingChannelCard(
    icon: ImageVector,
    accent: Color,
    badge: String,
    title: String,
    description: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
) {
    val palette = OnduneColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(28.dp),
        accentTint = accent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f))
                        .border(1.dp, accent.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = palette.textPrimary,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent)
                        .applePressable(pressedScale = 0.95f, onClick = onPrimary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                    )
                }
                LiquidGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .applePressable(pressedScale = 0.95f, onClick = onSecondary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = secondaryLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
