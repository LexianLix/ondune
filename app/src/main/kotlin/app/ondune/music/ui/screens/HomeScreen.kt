package app.ondune.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import app.ondune.music.ui.graphics.LiquidGlassCircleButton
import app.ondune.music.ui.graphics.LiquidGlassSurface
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
    val palette = OnduneColors.current
    val scope = rememberCoroutineScope()
    val refreshSpin = remember { Animatable(0f) }
    var themeBtnCenter by remember { mutableStateOf(Offset.Zero) }
    var activeChannel by remember { mutableStateOf(0) } // 0 = 音乐, 1 = 播客, 2 = 听书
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

    val ambientAccent by animateColorAsState(atmosphere.accent, tween(900), label = "homeAmb2")
    val listState = rememberLazyListState()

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
            // Personalized Editorial Header with Live Avatar & Liquid Glass Action Orbs
            item("home_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .applePressable(pressedScale = 0.97f, onClick = onOpenAccount)
                            .padding(end = 8.dp, top = 2.dp, bottom = 2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceElevated)
                                .border(
                                    width = 1.5.dp,
                                    brush = Brush.linearGradient(listOf(palette.accent, ambientAccent)),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (signedIn != null && !signedIn.user.avatarUrl.isNullOrBlank()) {
                                OnduneArtwork(
                                    url = signedIn.user.avatarUrl,
                                    contentDescription = signedIn.user.name,
                                    shape = CircleShape,
                                    borderWidth = 0.dp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = "账号",
                                    tint = palette.accent,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = timeGreeting,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                            )
                            Text(
                                text = signedIn?.user?.name ?: "Ondune 音潋",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 22.sp,
                                ),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Signature Liquid Glass Pill Entry for Image 1: 3D Acrylic CD Shelf
                        LiquidGlassSurface(
                            shape = CircleShape,
                            blurRadius = 16.dp,
                            borderWidth = 0.75.dp,
                            modifier = Modifier
                                .height(40.dp)
                                .applePressable(pressedScale = 0.92f, onClick = onOpenCdShelf),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Album,
                                    contentDescription = "3D 唱片架",
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "唱片架",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                            }
                        }

                        LiquidGlassCircleButton(
                            onClick = { onToggleThemeWithReveal(themeBtnCenter) },
                            size = 40.dp,
                            modifier = Modifier.onGloballyPositioned { coords ->
                                val pos = coords.positionInWindow()
                                themeBtnCenter = Offset(
                                    pos.x + coords.size.width / 2f,
                                    pos.y + coords.size.height / 2f,
                                )
                            },
                        ) {
                            Icon(
                                imageVector = if (palette.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "切换浅色/深色",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        LiquidGlassCircleButton(
                            onClick = onOpenSearch,
                            size = 40.dp,
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "搜索", tint = palette.textPrimary, modifier = Modifier.size(21.dp))
                        }
                    }
                }
            }

            // Top Channel Switcher (音乐 · 播客 · 听书) keeping symmetric bottom dock clean!
            item("home_channel_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val channels = listOf(
                        Triple("音乐", Icons.Rounded.MusicNote, palette.accent),
                        Triple("播客", Icons.Rounded.Podcasts, Color(0xFFA855F7)),
                        Triple("听书", Icons.Rounded.Headphones, Color(0xFFF97316)),
                    )
                    channels.forEachIndexed { idx, (label, icon, accent) ->
                        val active = activeChannel == idx
                        LiquidGlassSurface(
                            shape = CircleShape,
                            accentTint = if (active) accent else Color.Transparent,
                            modifier = Modifier
                                .height(38.dp)
                                .applePressable(pressedScale = 0.94f) { activeChannel = idx },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (active) accent else palette.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (active) palette.textPrimary else palette.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            if (activeChannel == 1) {
                item("channel_podcast_live") {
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
                                CollectionKind.PLAYLIST,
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
                }
            } else if (activeChannel == 2) {
                item("channel_audiobook_live") {
                    AudiobookChannelSection(
                        state = state,
                        feeds = podcastFeeds,
                        onEnsureHotLoaded = viewModel::loadXimalayaHotIfNeeded,
                        onSearchXimalaya = { q -> viewModel.searchXimalaya(q, onMessage) },
                        onOpenOrSubscribeAlbum = { item ->
                            viewModel.subscribeXimalayaAlbum(item.feedUrl) { msg, feed ->
                                onMessage(msg)
                                if (feed != null) {
                                    onOpenCollection(
                                        CollectionKind.PLAYLIST,
                                        feed.id,
                                        feed.title,
                                        feed.author.ifBlank { "${feed.episodes.size} 集" },
                                        feed.coverUrl,
                                        false,
                                        false,
                                    )
                                }
                            }
                        },
                        onOpenFeed = { feed ->
                            onOpenCollection(
                                CollectionKind.PLAYLIST,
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
                val radarOrFallback = feed.radar.ifEmpty { feed.daily }.ifEmpty { feed.newSongs }

                // Compact Interactive 3-Card Liquid Glass Shortcut Strip (eliminates top empty air!)
                item("home_quick_strip") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HomeShortcutPill(
                            icon = Icons.Rounded.Album,
                            label = "3D 唱片架",
                            accent = palette.accent,
                            onClick = onOpenCdShelf,
                            modifier = Modifier.weight(1f),
                        )
                        HomeShortcutPill(
                            icon = Icons.Rounded.NewReleases,
                            label = "新歌速递",
                            accent = Color(0xFF38BDF8),
                            onClick = {
                                onOpenCollection(
                                    CollectionKind.NEW_SONGS,
                                    "new_songs",
                                    "新歌速递",
                                    "最新发行精选",
                                    feed.newSongs.firstOrNull()?.coverUrl,
                                    false,
                                    false,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                        HomeShortcutPill(
                            icon = Icons.Rounded.Leaderboard,
                            label = "榜单广场",
                            accent = Color(0xFFF59E0B),
                            onClick = onOpenBrowse,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Asymmetric Modern Editorial Bento Hero (organic, playful, non-uniform!)
                item("home_hero_cards") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .height(252.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DailyRecommendationCard(
                            dayOfMonth = dayOfMonth,
                            count = dailyOrNew.size,
                            subtitleText = if (feed.daily.isNotEmpty()) "今日歌单 · ${feed.daily.size} 首" else "热门新歌 · ${dailyOrNew.size} 首",
                            coverUrl = dailyOrNew.firstOrNull()?.coverUrl,
                            onClick = {
                                if (feed.daily.isNotEmpty()) {
                                    onOpenCollection(
                                        CollectionKind.DAILY,
                                        "daily",
                                        "每日推荐",
                                        "今日歌单 · ${feed.daily.size} 首",
                                        feed.daily.firstOrNull()?.coverUrl,
                                        false,
                                        false,
                                    )
                                } else {
                                    onOpenCollection(
                                        CollectionKind.NEW_SONGS,
                                        "new_songs",
                                        "每日推荐",
                                        "热门新歌推荐",
                                        dailyOrNew.firstOrNull()?.coverUrl,
                                        false,
                                        false,
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1.18f)
                                .fillMaxSize(),
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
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
                                            "私人漫游电台",
                                            feed.radar.firstOrNull()?.coverUrl,
                                            false,
                                            false,
                                        )
                                    } else {
                                        onOpenCollection(
                                            CollectionKind.NEW_SONGS,
                                            "new_songs",
                                            "猜你喜欢",
                                            "为你精选的热门好歌",
                                            radarOrFallback.firstOrNull()?.coverUrl,
                                            false,
                                            false,
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1.25f)
                                    .fillMaxWidth(),
                            )

                            Row(
                                modifier = Modifier
                                    .weight(0.85f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                HomeQuickActionTile(
                                    icon = Icons.Rounded.Leaderboard,
                                    label = "巅峰榜",
                                    tint = Color(0xFFFB7185),
                                    onClick = {
                                        val topChart = feed.charts.firstOrNull()
                                        if (topChart != null) {
                                            onOpenCollection(CollectionKind.CHART, topChart.id, topChart.title, "实时人气飙升", topChart.coverUrl, false, false)
                                        } else onOpenBrowse()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .graphicsLayer { rotationZ = -1.4f },
                                )
                                HomeQuickActionTile(
                                    icon = Icons.Rounded.Explore,
                                    label = "广场",
                                    tint = Color(0xFF38BDF8),
                                    onClick = onOpenBrowse,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .graphicsLayer { rotationZ = 1.4f },
                                )
                            }
                        }
                    }
                }

                // Organic Horizontal Mood & Shortcut Glass Chips
                item("home_quick_pills") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item("chip_newsongs") {
                            HomeFloatingGlassChip(
                                icon = Icons.Rounded.NewReleases,
                                label = "新歌速递",
                                tint = Color(0xFFA78BFA),
                                onClick = {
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
                        item("chip_radar") {
                            HomeFloatingGlassChip(
                                icon = Icons.Rounded.AutoAwesome,
                                label = "私人漫游 FM",
                                tint = Color(0xFF34D399),
                                onClick = { if (radarOrFallback.isNotEmpty()) onPlayOrExpand(radarOrFallback, 0) },
                            )
                        }
                        item("chip_browse") {
                            HomeFloatingGlassChip(
                                icon = Icons.Rounded.Explore,
                                label = "分类歌单",
                                tint = Color(0xFF38BDF8),
                                onClick = onOpenBrowse,
                            )
                        }
                        item("chip_search") {
                            HomeFloatingGlassChip(
                                icon = Icons.Rounded.Search,
                                label = "找你想听",
                                tint = Color(0xFFFB7185),
                                onClick = onOpenSearch,
                            )
                        }
                    }
                }

                // MusicOne 3-row Quick Picks
                if (radarOrFallback.isNotEmpty()) {
                    item("home_quick_picks") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val anchorTitle = radarOrFallback.first().title
                                Text(
                                    text = "听「$anchorTitle」也会喜欢",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(palette.surfaceElevated)
                                        .applePressable(pressedScale = 0.86f) {
                                            scope.launch {
                                                refreshSpin.animateTo(refreshSpin.value + 360f, tween(520))
                                            }
                                            viewModel.load(isRefresh = true)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "换一批",
                                        tint = palette.textSecondary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .graphicsLayer { rotationZ = refreshSpin.value },
                                    )
                                }
                            }

                            val columns = radarOrFallback.take(12).chunked(3)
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
                                actionLabel = "广场",
                                onActionClick = onOpenBrowse,
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(feed.featured, key = { it.id }) { playlist: Playlist ->
                                    SquareCoverCard(
                                        title = playlist.title,
                                        subtitle = playlist.description.ifBlank { "${playlist.trackCount} 首" },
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
                                title = "官方榜单",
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
                                        subtitle = "实时榜单",
                                        coverUrl = chart.coverUrl,
                                        size = 144.dp,
                                        onClick = {
                                            onOpenCollection(
                                                CollectionKind.CHART,
                                                chart.id,
                                                chart.title,
                                                "官方排行榜",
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

                // Infinite-Scroll Discovery Feed (keeps loading pages seamlessly as you scroll down!)
                if (state.discoveryPlaylists.isNotEmpty()) {
                    item("home_infinite_header") {
                        EditorialSectionHeader(
                            title = "无限发现",
                            subtitle = "继续下滑探索更多精选歌单",
                            actionLabel = "广场",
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
                                    CircularProgressIndicator(
                                        color = palette.accent,
                                        strokeWidth = 2.2.dp,
                                        modifier = Modifier.size(22.dp),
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

@Composable
private fun DailyRecommendationCard(
    dayOfMonth: String,
    count: Int,
    subtitleText: String,
    coverUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 18.dp, bottomStart = 20.dp, bottomEnd = 30.dp)
    Box(
        modifier = modifier
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.24f))
            .clip(shape)
            .background(Color(0xFF101218))
            .applePressable(pressedScale = 0.95f, onClick = onClick),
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
    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 28.dp, bottomStart = 24.dp, bottomEnd = 16.dp)
    val waveTransition = rememberInfiniteTransition(label = "radarWave")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    Box(
        modifier = modifier
            .shadow(14.dp, shape, ambientColor = Color(0xFF0B6B53).copy(alpha = 0.42f))
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF178B6B), Color(0xFF0C5F49), Color(0xFF073B2E))
                )
            )
            .applePressable(pressedScale = 0.95f, onClick = onClick),
    ) {
        // Living breathing sculptural soundwave bars
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseHeights = listOf(0.28f, 0.46f, 0.68f, 0.54f, 0.36f)
            val barW = size.width * 0.088f
            val gap = size.width * 0.044f
            val totalW = baseHeights.size * barW + (baseHeights.size - 1) * gap
            val startX = size.width - totalW - size.width * 0.10f
            val centerY = size.height * 0.48f
            baseHeights.forEachIndexed { idx, frac ->
                val pulse = 0.78f + 0.28f * sin(wavePhase + idx * 0.95f)
                val h = size.height * 0.34f * frac * pulse
                val x = startX + idx * (barW + gap)
                drawRoundRect(
                    color = Color(0xFF7BF2B8).copy(alpha = 0.26f + idx * 0.09f),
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
                .background(Color.White.copy(alpha = 0.22f))
                .border(0.6.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = Color(0xFFECFFF5),
                modifier = Modifier.size(32.dp),
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFECFFF5).copy(alpha = 0.92f))
                    .applePressable(pressedScale = 0.86f, onClick = onMoreClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "查看列表",
                    tint = Color(0xFF0B4F3D),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
        ) {
            Text(
                text = "猜你喜欢",
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold),
                color = Color(0xFFF0FFF8),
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
