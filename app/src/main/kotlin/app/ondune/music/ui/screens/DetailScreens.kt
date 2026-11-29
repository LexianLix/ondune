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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.core.model.DownloadStatus
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.EditorialSectionHeader
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.QualityBadge
import app.ondune.music.ui.graphics.SongListRow
import app.ondune.music.ui.graphics.SquareCoverCard
import app.ondune.music.ui.graphics.rememberArtworkAtmosphere
import app.ondune.music.ui.state.ArtistViewModel
import app.ondune.music.ui.state.CollectionKind
import app.ondune.music.ui.state.CollectionViewModel
import app.ondune.music.ui.state.DownloadsViewModel
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.toFriendlyMessage

@Composable
fun CollectionDetailScreen(
    kind: CollectionKind,
    id: String,
    title: String,
    subtitle: String,
    coverUrl: String?,
    isOwned: Boolean,
    isCollected: Boolean,
    viewModel: CollectionViewModel,
    currentSongMid: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayQueue: (List<Song>, Int, Boolean) -> Unit,
    onSongMore: (Song, Boolean, (() -> Unit)?) -> Unit,
    onMessage: (String) -> Unit,
) {
    LaunchedEffect(kind, id) {
        viewModel.load(kind, id, title, subtitle, coverUrl, isOwned, isCollected)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    val atmosphere by rememberArtworkAtmosphere(state.coverUrl ?: coverUrl)

    Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            // Apple Music Atmospheric Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0.0f to atmosphere.primary.copy(alpha = if (palette.isDark) 0.58f else 0.30f),
                                0.65f to atmosphere.secondary.copy(alpha = if (palette.isDark) 0.28f else 0.10f),
                                1.0f to palette.background,
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(palette.surface.copy(alpha = 0.7f))
                                    .applePressable(pressedScale = 0.9f, onClick = onBack),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.textPrimary)
                            }
                            if (kind == CollectionKind.PLAYLIST && !state.isOwned) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(palette.surface.copy(alpha = 0.7f))
                                        .applePressable(pressedScale = 0.9f) { viewModel.toggleCollected(onMessage) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (state.isCollected) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = if (state.isCollected) "取消收藏" else "收藏歌单",
                                        tint = if (state.isCollected) palette.accent else palette.textPrimary,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        OnduneArtwork(
                            url = state.coverUrl,
                            contentDescription = state.title,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .size(216.dp)
                                .shadow(24.dp, RoundedCornerShape(18.dp), ambientColor = atmosphere.primary.copy(alpha = 0.5f)),
                        )

                        Spacer(Modifier.height(18.dp))

                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        val meta = buildString {
                            if (state.subtitle.isNotBlank()) append(state.subtitle)
                            if (state.songs.isNotEmpty()) {
                                if (isNotEmpty()) append(" · ")
                                append("${state.songs.size} 首")
                            }
                        }
                        if (meta.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        // Apple Music Twin Play / Shuffle Pill Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.accent)
                                    .applePressable(pressedScale = 0.96f, enabled = state.songs.isNotEmpty()) {
                                        onPlayQueue(state.songs, 0, false)
                                    },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(6.dp))
                                Text("播放", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surfaceElevated)
                                    .border(0.6.dp, palette.glassBorder, RoundedCornerShape(14.dp))
                                    .applePressable(pressedScale = 0.96f, enabled = state.songs.isNotEmpty()) {
                                        onPlayQueue(state.songs, 0, true)
                                    },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = palette.accent, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("随机播放", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.accent)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            when {
                state.loading -> {
                    item {
                        Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = palette.accent, strokeWidth = 2.4.dp)
                        }
                    }
                }
                state.error != null -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text(state.error.orEmpty(), color = palette.textSecondary)
                        }
                    }
                }
                state.songs.isEmpty() -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            Text("列表暂无歌曲", color = palette.textSecondary)
                        }
                    }
                }
                else -> {
                    itemsIndexed(state.songs, key = { idx, s -> "${s.mid}_$idx" }) { idx, song ->
                        SongListRow(
                            song = song,
                            isCurrent = song.mid == currentSongMid,
                            isPlaying = isPlaying,
                            trackNumber = if (kind == CollectionKind.ALBUM || kind == CollectionKind.CHART) idx + 1 else null,
                            showCover = kind != CollectionKind.ALBUM,
                            onClick = { onPlayQueue(state.songs, idx, false) },
                            onMoreClick = {
                                val removeCallback: (() -> Unit)? = if (kind == CollectionKind.PLAYLIST && state.isOwned) {
                                    { viewModel.removeSongFromOwnedPlaylist(song, onMessage) }
                                } else null
                                onSongMore(song, kind == CollectionKind.PLAYLIST && state.isOwned, removeCallback)
                            },
                        )
                    }
                    if (state.nextPage != null) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                if (state.loadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                } else {
                                    TextButton(onClick = viewModel::loadMore) {
                                        Text("加载更多曲目", color = palette.accent)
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
fun ArtistDetailScreen(
    artistMid: String,
    viewModel: ArtistViewModel,
    currentSongMid: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayQueue: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenAlbum: (String, String, String, String?) -> Unit,
) {
    LaunchedEffect(artistMid) { viewModel.load(artistMid) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    val atmosphere by rememberArtworkAtmosphere(state.details?.artist?.coverUrl)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to atmosphere.primary.copy(alpha = if (palette.isDark) 0.55f else 0.28f),
                            1.0f to palette.background,
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.surface.copy(alpha = 0.7f))
                                .applePressable(onClick = onBack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.textPrimary)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OnduneArtwork(
                        url = state.details?.artist?.coverUrl,
                        contentDescription = state.details?.artist?.name,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(164.dp)
                            .shadow(20.dp, CircleShape),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = state.details?.artist?.name ?: "歌手",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.textPrimary,
                    )
                }
            }
        }

        when {
            state.loading -> {
                item {
                    Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 2.4.dp)
                    }
                }
            }
            state.error != null -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(state.error.orEmpty(), color = palette.textSecondary)
                    }
                }
            }
            else -> {
                val details = state.details ?: return@LazyColumn
                if (details.songs.isNotEmpty()) {
                    item { EditorialSectionHeader(title = "热门歌曲") }
                    itemsIndexed(details.songs, key = { idx, s -> "${s.mid}_$idx" }) { idx, song ->
                        SongListRow(
                            song = song,
                            isCurrent = song.mid == currentSongMid,
                            isPlaying = isPlaying,
                            onClick = { onPlayQueue(details.songs, idx) },
                            onMoreClick = { onSongMore(song) },
                        )
                    }
                }
                if (details.albums.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            EditorialSectionHeader(title = "发行专辑")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(details.albums, key = { it.mid }) { album ->
                                    SquareCoverCard(
                                        title = album.title,
                                        subtitle = details.artist.name,
                                        coverUrl = album.coverUrl,
                                        onClick = { onOpenAlbum(album.mid, album.title, details.artist.name, album.coverUrl) },
                                    )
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
fun DownloadsScreen(
    viewModel: DownloadsViewModel,
    bottomPadding: Dp,
    onBack: () -> Unit,
) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val palette = OnduneColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.textPrimary)
            }
            Spacer(Modifier.width(4.dp))
            Column {
                Text("离线缓存", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                Text("应用私有目录密文缓存，回放时自动按账号权限解密", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
        }

        if (tasks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无离线缓存任务", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(tasks, key = { it.id }) { task ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surface)
                            .border(0.5.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = task.songMid,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    QualityBadge(quality = task.quality)
                                }
                                Spacer(Modifier.height(4.dp))
                                val statusLabel = when (task.status) {
                                    DownloadStatus.QUEUED -> "等待下载"
                                    DownloadStatus.DOWNLOADING -> "下载中 · ${task.downloadedBytes / 1024} KB"
                                    DownloadStatus.COMPLETED -> "已完成 · ${task.downloadedBytes / 1024} KB"
                                    DownloadStatus.FAILED -> task.error?.toFriendlyMessage() ?: "下载失败"
                                }
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (task.status == DownloadStatus.FAILED) Color(0xFFFF453A) else palette.textSecondary,
                                )
                            }
                            IconButton(onClick = { viewModel.remove(task.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "移除任务", tint = palette.textSecondary)
                            }
                        }
                        if (task.status == DownloadStatus.DOWNLOADING) {
                            val total = task.totalBytes
                            Spacer(Modifier.height(8.dp))
                            if (total != null && total > 0L) {
                                LinearProgressIndicator(
                                    progress = { (task.downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                                    color = palette.accent,
                                    trackColor = palette.surfaceElevated,
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = palette.accent,
                                    trackColor = palette.surfaceElevated,
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
