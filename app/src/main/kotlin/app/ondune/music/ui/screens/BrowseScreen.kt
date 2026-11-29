package app.ondune.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.EditorialSectionHeader
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.ShimmerBox
import app.ondune.music.ui.graphics.SongListRow
import app.ondune.music.ui.graphics.SquareCoverCard
import app.ondune.music.ui.state.BrowseViewModel
import app.ondune.music.ui.state.CollectionKind
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable

@Composable
fun BrowseScreen(
    viewModel: BrowseViewModel,
    currentSongMid: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayQueue: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenCollection: (CollectionKind, String, String, String, String?, Boolean, Boolean) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = OnduneColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        item {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 20.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(palette.surfaceElevated)
                        .applePressable(pressedScale = 0.88f, onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
                Text(
                    text = "发现广场",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.textPrimary,
                )
            }
        }

        if (state.loading) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ShimmerBox(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(18.dp)))
                    ShimmerBox(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(18.dp)))
                }
            }
        } else if (state.error != null && state.charts.isEmpty() && state.newSongs.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(state.error.orEmpty(), color = palette.textSecondary)
                    TextButton(onClick = { viewModel.load() }) {
                        Text("重试", color = palette.accent)
                    }
                }
            }
        } else {
            // Official Charts
            if (state.charts.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EditorialSectionHeader(title = "排行榜", subtitle = "实时风向标")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(state.charts, key = { it.id }) { chart ->
                                val shape = RoundedCornerShape(18.dp)
                                Box(
                                    modifier = Modifier
                                        .width(204.dp)
                                        .height(126.dp)
                                        .clip(shape)
                                        .applePressable(pressedScale = 0.96f) {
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
                                ) {
                                    OnduneArtwork(
                                        url = chart.coverUrl,
                                        contentDescription = chart.title,
                                        shape = shape,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Black.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.78f))
                                                )
                                            )
                                    )
                                    Text(
                                        text = chart.title,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Playlist Categories & Playlists
            if (state.categories.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EditorialSectionHeader(title = "歌单广场", subtitle = "按氛围与曲风探索")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(state.categories, key = { it.id }) { cat ->
                                val selected = cat.id == state.selectedCategoryId
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (selected) palette.accent else palette.surfaceElevated)
                                        .border(
                                            0.5.dp,
                                            if (selected) palette.accent else palette.glassBorder,
                                            RoundedCornerShape(16.dp),
                                        )
                                        .applePressable(pressedScale = 0.94f) { viewModel.selectCategory(cat.id) }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        text = cat.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color.White else palette.textPrimary,
                                    )
                                }
                            }
                        }

                        if (state.categoryLoading) {
                            Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = palette.accent, strokeWidth = 2.4.dp)
                            }
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(state.categoryPlaylists, key = { it.id }) { pl ->
                                    SquareCoverCard(
                                        title = pl.title,
                                        subtitle = pl.description.ifBlank { "${pl.trackCount} 首" },
                                        coverUrl = pl.coverUrl,
                                        onClick = {
                                            onOpenCollection(
                                                CollectionKind.PLAYLIST,
                                                pl.id,
                                                pl.title,
                                                pl.description,
                                                pl.coverUrl,
                                                pl.isOwned,
                                                pl.isCollected,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Popular Artists
            if (state.popularArtists.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EditorialSectionHeader(title = "热门歌手")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(state.popularArtists, key = { it.mid }) { artist ->
                                SquareCoverCard(
                                    title = artist.name,
                                    subtitle = null,
                                    coverUrl = artist.coverUrl,
                                    size = 104.dp,
                                    isCircle = true,
                                    onClick = { onOpenArtist(artist.mid) },
                                )
                            }
                        }
                    }
                }
            }

            // New Albums
            if (state.newAlbums.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EditorialSectionHeader(title = "最新专辑")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(state.newAlbums, key = { it.mid }) { album ->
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

            // New Songs
            if (state.newSongs.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorialSectionHeader(
                            title = "新歌速递",
                            actionLabel = "全部",
                            onActionClick = {
                                onOpenCollection(
                                    CollectionKind.NEW_SONGS,
                                    "new_songs",
                                    "新歌速递",
                                    "最新上架单曲",
                                    state.newSongs.firstOrNull()?.coverUrl,
                                    false,
                                    false,
                                )
                            },
                        )
                        state.newSongs.take(8).forEachIndexed { idx, song ->
                            SongListRow(
                                song = song,
                                isCurrent = song.mid == currentSongMid,
                                isPlaying = isPlaying,
                                onClick = { onPlayQueue(state.newSongs, idx) },
                                onMoreClick = { onSongMore(song) },
                            )
                        }
                    }
                }
            }
        }
    }
}
