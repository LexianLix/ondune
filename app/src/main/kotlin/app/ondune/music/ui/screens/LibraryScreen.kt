package app.ondune.music.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.core.model.Playlist
import app.ondune.music.ui.graphics.EditorialSectionHeader
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.SquareCoverCard
import app.ondune.music.ui.state.CollectionKind
import app.ondune.music.ui.state.LibraryViewModel
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    bottomPadding: Dp,
    onMessage: (String) -> Unit,
    onOpenCollection: (CollectionKind, String, String, String, String?, Boolean, Boolean) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recents by viewModel.recentPlays.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "LIBRARY",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "资料库",
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.textPrimary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceElevated)
                            .border(0.6.dp, palette.glassBorder, CircleShape)
                            .applePressable(pressedScale = 0.9f) { showCreateDialog = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "新建歌单", tint = palette.accent, modifier = Modifier.size(22.dp))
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
                        Icon(Icons.Rounded.Settings, contentDescription = "设置", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Apple Music Grouped Navigation Rows
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surface)
                    .border(0.5.dp, palette.glassBorder, RoundedCornerShape(18.dp)),
            ) {
                LibraryEntryRow(
                    icon = Icons.Rounded.Favorite,
                    title = "我喜欢的音乐",
                    trailing = "${state.likedCount} 首",
                    onClick = {
                        onOpenCollection(CollectionKind.LIKED, "liked", "我喜欢的音乐", "珍藏的每一段旋律", null, false, false)
                    },
                )
                HorizontalDivider(color = palette.divider, thickness = 0.5.dp, modifier = Modifier.padding(start = 54.dp))
                LibraryEntryRow(
                    icon = Icons.Rounded.History,
                    title = "最近播放",
                    trailing = "${recents.size} 首",
                    onClick = {
                        onOpenCollection(
                            CollectionKind.RECENT,
                            "recent",
                            "最近播放",
                            "按播放时间倒序记录",
                            recents.firstOrNull()?.song?.coverUrl,
                            false,
                            false,
                        )
                    },
                )
                HorizontalDivider(color = palette.divider, thickness = 0.5.dp, modifier = Modifier.padding(start = 54.dp))
                LibraryEntryRow(
                    icon = Icons.Rounded.DownloadDone,
                    title = "离线缓存",
                    trailing = "密文管理",
                    onClick = onOpenDownloads,
                )
            }
        }

        // Owned Playlists
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialSectionHeader(
                    title = "自建歌单",
                    actionLabel = "新建",
                    onActionClick = { showCreateDialog = true },
                )
                if (state.ownPlaylists.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surface)
                            .border(0.5.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                            .applePressable { showCreateDialog = true }
                            .padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("轻点创建你的第一个私人歌单", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                } else {
                    PlaylistTwoColumnGrid(
                        playlists = state.ownPlaylists,
                        onOpen = { pl ->
                            onOpenCollection(
                                CollectionKind.PLAYLIST,
                                pl.id,
                                pl.title,
                                pl.description.ifBlank { "${pl.trackCount} 首" },
                                pl.coverUrl,
                                true,
                                false,
                            )
                        },
                        onSecondaryAction = { pl -> viewModel.deletePlaylist(pl, onMessage) },
                    )
                }
            }
        }

        // Collected Playlists
        if (state.collectedPlaylists.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditorialSectionHeader(title = "收藏歌单")
                    PlaylistTwoColumnGrid(
                        playlists = state.collectedPlaylists,
                        onOpen = { pl ->
                            onOpenCollection(
                                CollectionKind.PLAYLIST,
                                pl.id,
                                pl.title,
                                pl.description.ifBlank { "${pl.trackCount} 首" },
                                pl.coverUrl,
                                false,
                                true,
                            )
                        },
                        onSecondaryAction = { pl -> viewModel.uncollectPlaylist(pl, onMessage) },
                    )
                }
            }
        }

        // Collected Albums
        if (state.collectedAlbums.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditorialSectionHeader(title = "收藏专辑")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(state.collectedAlbums, key = { it.mid }) { album ->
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

        // Followed Artists
        if (state.followedArtists.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditorialSectionHeader(title = "关注歌手")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(state.followedArtists, key = { it.mid }) { artist ->
                            SquareCoverCard(
                                title = artist.name,
                                subtitle = null,
                                coverUrl = artist.coverUrl,
                                size = 96.dp,
                                isCircle = true,
                                onClick = { onOpenArtist(artist.mid) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("新建歌单") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("例如：深夜慢听") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (title.isNotBlank()) {
                            viewModel.createPlaylist(title, onMessage)
                            showCreateDialog = false
                        }
                    },
                ) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun LibraryEntryRow(
    icon: ImageVector,
    title: String,
    trailing: String,
    onClick: () -> Unit,
) {
    val palette = OnduneColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .applePressable(pressedScale = 0.985f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = trailing,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun PlaylistTwoColumnGrid(
    playlists: List<Playlist>,
    onOpen: (Playlist) -> Unit,
    onSecondaryAction: (Playlist) -> Unit,
) {
    val palette = OnduneColors.current
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        playlists.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                rowItems.forEach { playlist ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .applePressable(pressedScale = 0.96f) { onOpen(playlist) },
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                            OnduneArtwork(
                                url = playlist.coverUrl,
                                contentDescription = playlist.title,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxSize(),
                            )
                            IconButton(
                                onClick = { onSecondaryAction(playlist) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = if (playlist.isOwned) "删除歌单" else "取消收藏",
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = playlist.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${playlist.trackCount} 首曲目",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
