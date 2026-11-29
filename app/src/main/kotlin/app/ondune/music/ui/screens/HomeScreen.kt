package app.ondune.music.ui.screens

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
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.core.model.Album
import app.ondune.music.core.model.AuthState
import app.ondune.music.core.model.Chart
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.EditorialSectionHeader
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.ShimmerBox
import app.ondune.music.ui.graphics.SongListRow
import app.ondune.music.ui.graphics.SquareCoverCard
import app.ondune.music.ui.state.CollectionKind
import app.ondune.music.ui.state.HomeViewModel
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    authState: AuthState,
    useMockData: Boolean,
    currentSongMid: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onPlayQueue: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenCollection: (CollectionKind, String, String, String, String?, Boolean, Boolean) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    val greeting = rememberGreeting()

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
            // Editorial Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "现在就听",
                            style = MaterialTheme.typography.displaySmall,
                            color = palette.textPrimary,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (useMockData) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.accentSoft)
                                    .applePressable(onClick = onOpenSettings)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "演示曲库",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceElevated)
                                .border(0.6.dp, palette.glassBorder, CircleShape)
                                .applePressable(pressedScale = 0.9f, onClick = onOpenSettings),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "设置",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceElevated)
                                .border(0.8.dp, palette.accent.copy(alpha = 0.45f), CircleShape)
                                .applePressable(pressedScale = 0.9f, onClick = onOpenAccount),
                            contentAlignment = Alignment.Center,
                        ) {
                            val avatar = (authState as? AuthState.SignedIn)?.user?.avatarUrl
                            if (!avatar.isNullOrBlank()) {
                                OnduneArtwork(
                                    url = avatar,
                                    contentDescription = "账号",
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = "账号登录",
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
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

                // Hero Editorial Cards (Daily 30, Personal Radar, Featured)
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (feed.daily.isNotEmpty()) {
                            item("hero_daily") {
                                EditorialHeroCard(
                                    eyebrow = "今日专属",
                                    title = "每日推荐 30 首",
                                    subtitle = "根据你的听歌口味每日更新",
                                    coverUrl = feed.daily.first().coverUrl,
                                    accentTint = Color(0xFFD92053),
                                    onCardClick = {
                                        onOpenCollection(
                                            CollectionKind.DAILY,
                                            "daily",
                                            "每日推荐 30 首",
                                            "每日为你精选的好歌",
                                            feed.daily.first().coverUrl,
                                            false,
                                            false,
                                        )
                                    },
                                    onPlayClick = { onPlayQueue(feed.daily, 0) },
                                )
                            }
                        }
                        if (feed.radar.isNotEmpty()) {
                            item("hero_radar") {
                                EditorialHeroCard(
                                    eyebrow = "猜你喜欢",
                                    title = "私人雷达",
                                    subtitle = "从熟悉旋律出发，发现下一首挚爱",
                                    coverUrl = feed.radar.first().coverUrl,
                                    accentTint = Color(0xFF4F32B3),
                                    onCardClick = {
                                        onOpenCollection(
                                            CollectionKind.RADAR,
                                            "radar",
                                            "私人雷达",
                                            "为你定制的灵感曲单",
                                            feed.radar.first().coverUrl,
                                            false,
                                            false,
                                        )
                                    },
                                    onPlayClick = { onPlayQueue(feed.radar, 0) },
                                )
                            }
                        }
                        items(feed.featured.take(4), key = { "hero_${it.id}" }) { playlist ->
                            EditorialHeroCard(
                                eyebrow = "精选歌单",
                                title = playlist.title,
                                subtitle = playlist.description.ifBlank { "${playlist.trackCount} 首精选曲目" },
                                coverUrl = playlist.coverUrl,
                                accentTint = Color(0xFF1F4E78),
                                onCardClick = {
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
                                onPlayClick = {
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

                // Quick Picks (Apple Music 3-row horizontal song columns)
                if (feed.daily.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            EditorialSectionHeader(
                                title = "快速点播",
                                subtitle = "轻点即刻沉浸",
                                actionLabel = "全部",
                                onActionClick = {
                                    onOpenCollection(
                                        CollectionKind.DAILY,
                                        "daily",
                                        "每日推荐 30 首",
                                        "今日精选",
                                        feed.daily.first().coverUrl,
                                        false,
                                        false,
                                    )
                                },
                            )
                            val columns = feed.daily.take(12).chunked(3)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(columns.size) { colIndex ->
                                    val chunk = columns[colIndex]
                                    Column(
                                        modifier = Modifier.width(308.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        chunk.forEachIndexed { rowIdx, song ->
                                            val globalIdx = colIndex * 3 + rowIdx
                                            SongListRow(
                                                song = song,
                                                isCurrent = song.mid == currentSongMid,
                                                isPlaying = isPlaying,
                                                onClick = { onPlayQueue(feed.daily, globalIdx) },
                                                onMoreClick = { onSongMore(song) },
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(palette.surface.copy(alpha = 0.7f)),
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
                    item {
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

                // New Albums
                if (feed.newAlbums.isNotEmpty()) {
                    item {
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

                // Charts
                if (feed.charts.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            EditorialSectionHeader(title = "官方榜单")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(feed.charts, key = { it.id }) { chart: Chart ->
                                    SquareCoverCard(
                                        title = chart.title,
                                        subtitle = "热歌趋势",
                                        coverUrl = chart.coverUrl,
                                        size = 142.dp,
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

                // New Songs
                if (feed.newSongs.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EditorialSectionHeader(
                                title = "新歌速递",
                                actionLabel = "更多",
                                onActionClick = {
                                    onOpenCollection(
                                        CollectionKind.NEW_SONGS,
                                        "new_songs",
                                        "新歌速递",
                                        "最新发行单曲",
                                        feed.newSongs.firstOrNull()?.coverUrl,
                                        false,
                                        false,
                                    )
                                },
                            )
                            feed.newSongs.take(6).forEachIndexed { idx, song ->
                                SongListRow(
                                    song = song,
                                    isCurrent = song.mid == currentSongMid,
                                    isPlaying = isPlaying,
                                    onClick = { onPlayQueue(feed.newSongs, idx) },
                                    onMoreClick = { onSongMore(song) },
                                )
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
                                text = "部分推荐栏目需要登录 QQ 音乐账号或网络恢复后展示",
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
private fun EditorialHeroCard(
    eyebrow: String,
    title: String,
    subtitle: String,
    coverUrl: String?,
    accentTint: Color,
    onCardClick: () -> Unit,
    onPlayClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .width(264.dp)
            .height(292.dp)
            .shadow(16.dp, shape, ambientColor = accentTint.copy(alpha = 0.4f))
            .clip(shape)
            .applePressable(pressedScale = 0.96f, onClick = onCardClick),
    ) {
        OnduneArtwork(
            url = coverUrl,
            contentDescription = title,
            shape = shape,
            modifier = Modifier.fillMaxSize(),
        )
        // Rich editorial gradient mask at bottom
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.10f),
                        0.45f to Color.Transparent,
                        0.72f to accentTint.copy(alpha = 0.72f),
                        1.0f to Color.Black.copy(alpha = 0.88f),
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.36f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    .applePressable(pressedScale = 0.86f, onClick = onPlayClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "播放",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeLoadingSkeleton() {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ShimmerBox(Modifier.width(240.dp).height(260.dp).clip(RoundedCornerShape(22.dp)))
            ShimmerBox(Modifier.width(140.dp).height(260.dp).clip(RoundedCornerShape(22.dp)))
        }
        repeat(4) {
            ShimmerBox(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(12.dp)))
        }
    }
}

private fun rememberGreeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "早安 · ONDUNE"
    in 12..17 -> "午后时光 · ONDUNE"
    in 18..22 -> "晚安微光 · ONDUNE"
    else -> "深夜静听 · ONDUNE"
}
