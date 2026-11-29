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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.SolidColor
import app.ondune.music.ui.graphics.LiquidGlassCircleButton
import app.ondune.music.ui.graphics.LiquidGlassSurface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade

/**
 * MusicOne-inspired Full-Bleed Playlist / Album / Chart Detail screen with clean natural vertical flow
 * and pinned floating frosted navigation buttons.
 */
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
    onPlayOrExpand: (List<Song>, Int, Boolean) -> Unit,
    onSongMore: (Song, Boolean, (() -> Unit)?) -> Unit,
    onOpenDownloads: () -> Unit,
    onMessage: (String) -> Unit,
) {
    LaunchedEffect(kind, id) {
        viewModel.load(kind, id, title, subtitle, coverUrl, isOwned, isCollected)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    val context = LocalContext.current
    var filterQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableIntStateOf(0) } // 0=默认, 1=歌名, 2=歌手
    val sortLabels = listOf("默认", "按歌名", "按歌手")

    val displayedSongs = remember(state.songs, filterQuery, sortMode) {
        val q = filterQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) state.songs else state.songs.filter { s ->
            s.title.lowercase().contains(q) || s.artists.any { it.name.lowercase().contains(q) } ||
                (s.album?.title?.lowercase()?.contains(q) == true)
        }
        when (sortMode) {
            1 -> filtered.sortedBy { it.title.lowercase() }
            2 -> filtered.sortedBy { it.artists.firstOrNull()?.name?.lowercase().orEmpty() }
            else -> filtered
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            // Natural Flow Hero (Zero hardcoded top overlap!)
            item("collection_hero") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val heroUrl = state.coverUrl ?: coverUrl
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                            .background(palette.surfaceElevated)
                    ) {
                        if (!heroUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(heroUrl)
                                    .crossfade(300)
                                    .build(),
                                contentDescription = state.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.24f),
                                        0.48f to Color.Transparent,
                                        0.85f to palette.background.copy(alpha = 0.72f),
                                        1.0f to Color.Transparent,
                                    )
                                )
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (state.songs.isNotEmpty()) "QQ 音乐 · ${state.songs.size} 首" else "QQ 音乐",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )

                        Spacer(Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LiquidGlassCircleButton(
                                onClick = { if (displayedSongs.isNotEmpty()) onPlayOrExpand(displayedSongs, 0, true) },
                                size = 48.dp,
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = "随机播放", tint = palette.textPrimary, modifier = Modifier.size(21.dp))
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(25.dp))
                                    .background(palette.primaryButtonBg)
                                    .applePressable(pressedScale = 0.96f, enabled = displayedSongs.isNotEmpty()) {
                                        onPlayOrExpand(displayedSongs, 0, false)
                                    },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.primaryButtonFg, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "播放全部",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.primaryButtonFg,
                                )
                            }

                            LiquidGlassCircleButton(
                                onClick = onOpenDownloads,
                                size = 48.dp,
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "缓存管理", tint = palette.textPrimary, modifier = Modifier.size(21.dp))
                            }
                        }

                        if (state.subtitle.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = state.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Liquid Glass In-Playlist Search & Sort Bar
                        if (state.songs.size > 3) {
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LiquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                            if (filterQuery.isEmpty()) {
                                                Text("在列表内搜索歌曲或歌手…", style = MaterialTheme.typography.bodySmall, color = palette.textTertiary, maxLines = 1)
                                            }
                                            BasicTextField(
                                                value = filterQuery,
                                                onValueChange = { filterQuery = it },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                                                cursorBrush = SolidColor(palette.accent),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        if (filterQuery.isNotEmpty()) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "清空",
                                                tint = palette.textSecondary,
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .applePressable { filterQuery = "" },
                                            )
                                        }
                                    }
                                }
                                LiquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .applePressable(pressedScale = 0.92f) { sortMode = (sortMode + 1) % sortLabels.size },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "排序", tint = palette.accent, modifier = Modifier.size(16.dp))
                                        Text(sortLabels[sortMode], style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                        Spacer(Modifier.height(6.dp))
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
                displayedSongs.isEmpty() -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            Text(if (filterQuery.isNotBlank()) "未找到匹配「$filterQuery」的歌曲" else "列表暂无歌曲", color = palette.textSecondary)
                        }
                    }
                }
                else -> {
                    itemsIndexed(displayedSongs, key = { idx, s -> "${s.mid}_$idx" }) { idx, song ->
                        SongListRow(
                            song = song,
                            isCurrent = song.mid == currentSongMid,
                            isPlaying = isPlaying,
                            trackNumber = if (kind == CollectionKind.ALBUM || kind == CollectionKind.CHART) idx + 1 else null,
                            showCover = kind != CollectionKind.ALBUM,
                            onClick = { onPlayOrExpand(displayedSongs, idx, false) },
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

        // Pinned Floating Top Back & Collect Buttons (always reachable while scrolling!)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.36f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                    .applePressable(pressedScale = 0.88f, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White, modifier = Modifier.size(21.dp))
            }

            if (kind == CollectionKind.PLAYLIST && !state.isOwned) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.36f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        .applePressable(pressedScale = 0.88f) { viewModel.toggleCollected(onMessage) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isCollected) Icons.Rounded.Check else Icons.Rounded.Add,
                        contentDescription = if (state.isCollected) "已收藏" else "收藏歌单",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp),
                    )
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
    onPlayOrExpand: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenAlbum: (String, String, String, String?) -> Unit,
) {
    LaunchedEffect(artistMid) { viewModel.load(artistMid) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    val atmosphere by rememberArtworkAtmosphere(state.details?.artist?.coverUrl)

    Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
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
                        .padding(top = 56.dp, start = 20.dp, end = 20.dp, bottom = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                                onClick = { onPlayOrExpand(details.songs, idx) },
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

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(palette.surface.copy(alpha = 0.78f))
                .applePressable(pressedScale = 0.88f, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.textPrimary)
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
                Text("私有目录密文缓存，回放时按账号权限解密", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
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
