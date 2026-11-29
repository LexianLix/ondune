package app.ondune.music.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreHoriz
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.core.model.Album
import app.ondune.music.core.model.Chart
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.AnimatedEqualizerBars
import app.ondune.music.ui.graphics.EditorialSectionHeader
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.ShimmerBox
import app.ondune.music.ui.graphics.SquareCoverCard
import app.ondune.music.ui.graphics.StaggeredEntrance
import app.ondune.music.ui.state.CollectionKind
import app.ondune.music.ui.state.HomeViewModel
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.OnduneSprings
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    currentSongMid: String?,
    isPlaying: Boolean,
    isSongLiked: (Song) -> Boolean,
    bottomPadding: Dp,
    onPlayQueue: (List<Song>, Int) -> Unit,
    onToggleLike: (Song) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenCollection: (CollectionKind, String, String, String, String?, Boolean, Boolean) -> Unit,
    onOpenSearch: () -> Unit,
    onToggleThemeWithReveal: (Offset) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    val scope = rememberCoroutineScope()
    val refreshSpin = remember { Animatable(0f) }
    var themeBtnCenter by remember { mutableStateOf(Offset.Zero) }
    val dayOfMonth = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH).toString() }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.load(isRefresh = true) },
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            // MusicOne-style ultra-clean header: Huge bold title + crisp circular icons
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "首页",
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.textPrimary,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Theme toggle with circular ripple reveal origin capture
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInWindow()
                                    themeBtnCenter = Offset(
                                        pos.x + coords.size.width / 2f,
                                        pos.y + coords.size.height / 2f,
                                    )
                                }
                                .clip(CircleShape)
                                .background(palette.surfaceElevated.copy(alpha = 0.85f))
                                .applePressable(pressedScale = 0.88f) {
                                    onToggleThemeWithReveal(themeBtnCenter)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (palette.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "切换浅色/深色",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceElevated.copy(alpha = 0.85f))
                                .applePressable(pressedScale = 0.88f, onClick = onOpenSearch),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "搜索",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            if (state.loading) {
                item { HomeLoadingSkeleton() }
            } else if (state.error != null && state.feed.daily.isEmpty() && state.feed.featured.isEmpty()) {
                item {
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

                // MusicOne Signature Twin Side-by-Side Hero Cards (Daily 30 + Guess You Like)
                item {
                    StaggeredEntrance(index = 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Left: Daily Recommendation with Date Circle Badge
                            DailyRecommendationCard(
                                dayOfMonth = dayOfMonth,
                                count = feed.daily.size,
                                coverUrl = feed.daily.firstOrNull()?.coverUrl,
                                onClick = {
                                    onOpenCollection(
                                        CollectionKind.DAILY,
                                        "daily",
                                        "每日推荐",
                                        "今日歌单 · ${feed.daily.size} 首",
                                        feed.daily.firstOrNull()?.coverUrl,
                                        false,
                                        false,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )

                            // Right: Guess You Like with sculpted acoustic wave & heart graphic
                            GuessYouLikeCard(
                                onClick = {
                                    val pool = feed.radar.ifEmpty { feed.daily }
                                    if (pool.isNotEmpty()) onPlayQueue(pool, 0)
                                },
                                onMoreClick = {
                                    val pool = feed.radar.ifEmpty { feed.daily }
                                    onOpenCollection(
                                        CollectionKind.RADAR,
                                        "radar",
                                        "猜你喜欢",
                                        "私人漫游电台",
                                        pool.firstOrNull()?.coverUrl,
                                        false,
                                        false,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // MusicOne-style "听「xxx」也会喜欢" 3-row horizontal track shelf with inline heart
                val pickPool = feed.radar.ifEmpty { feed.daily }
                if (pickPool.isNotEmpty()) {
                    item {
                        StaggeredEntrance(index = 1) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    val anchorTitle = pickPool.first().title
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

                                val columns = pickPool.take(12).chunked(3)
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    items(columns.size) { colIdx ->
                                        val chunk = columns[colIdx]
                                        Column(
                                            modifier = Modifier.width(304.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            chunk.forEachIndexed { rowIdx, song ->
                                                val globalIdx = colIdx * 3 + rowIdx
                                                MusicOneQuickSongRow(
                                                    song = song,
                                                    isCurrent = song.mid == currentSongMid,
                                                    isPlaying = isPlaying,
                                                    isLiked = isSongLiked(song),
                                                    onClick = { onPlayQueue(pickPool, globalIdx) },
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
                }

                // Featured Playlists
                if (feed.featured.isNotEmpty()) {
                    item {
                        StaggeredEntrance(index = 2) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                EditorialSectionHeader(title = "精选歌单")
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(feed.featured, key = { it.id }) { playlist: Playlist ->
                                        SquareCoverCard(
                                            title = playlist.title,
                                            subtitle = playlist.description.ifBlank { "${playlist.trackCount} 首" },
                                            coverUrl = playlist.coverUrl,
                                            size = 154.dp,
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
                }

                // New Albums
                if (feed.newAlbums.isNotEmpty()) {
                    item {
                        StaggeredEntrance(index = 3) {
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
                                            size = 154.dp,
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
                }

                // Charts
                if (feed.charts.isNotEmpty()) {
                    item {
                        StaggeredEntrance(index = 4) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                EditorialSectionHeader(title = "官方榜单")
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(feed.charts, key = { it.id }) { chart: Chart ->
                                        SquareCoverCard(
                                            title = chart.title,
                                            subtitle = "热歌风向",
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
                }

                if (feed.unavailable.isNotEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.surfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = "部分个性化栏目需要登录后加载（可在「我的 → 账号」中扫码或手机登录）",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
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
    coverUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .height(210.dp)
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.25f))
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
                        0.0f to Color.Black.copy(alpha = 0.16f),
                        0.55f to Color.Black.copy(alpha = 0.28f),
                        1.0f to Color.Black.copy(alpha = 0.84f),
                    )
                )
        )
        // MusicOne signature top-left circular date badge + top-right chevron
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.90f)),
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
                text = "今日歌单 · ${count.coerceAtLeast(30)} 首",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.78f),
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
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .height(210.dp)
            .shadow(14.dp, shape, ambientColor = Color(0xFF0B6B53).copy(alpha = 0.35f))
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF157A5F), Color(0xFF0B5844), Color(0xFF073E31))
                )
            )
            .applePressable(pressedScale = 0.95f, onClick = onClick),
    ) {
        // Sculptural diagonal translucent soundwave bars graphic (homage to MusicOne's green card!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val heights = listOf(0.24f, 0.38f, 0.56f, 0.70f, 0.46f, 0.32f)
            val barW = size.width * 0.085f
            val gap = size.width * 0.048f
            val startX = size.width * 0.40f
            val baseY = size.height * 0.68f
            heights.forEachIndexed { idx, frac ->
                val h = size.height * 0.42f * frac
                val x = startX + idx * (barW + gap)
                drawRoundRect(
                    color = Color(0xFF7BF2B8).copy(alpha = 0.25f + idx * 0.07f),
                    topLeft = Offset(x, baseY - h * 0.85f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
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
                modifier = Modifier.size(34.dp),
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFECFFF5).copy(alpha = 0.92f))
                    .applePressable(pressedScale = 0.86f, onClick = onMoreClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "查看雷达列表",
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
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp, fontWeight = FontWeight.ExtraBold),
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
        Box(modifier = Modifier.size(56.dp)) {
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
private fun HomeLoadingSkeleton() {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ShimmerBox(Modifier.weight(1f).height(210.dp).clip(RoundedCornerShape(24.dp)))
            ShimmerBox(Modifier.weight(1f).height(210.dp).clip(RoundedCornerShape(24.dp)))
        }
        repeat(3) {
            ShimmerBox(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)))
        }
    }
}
