package app.ondune.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.rounded.Sync
import app.ondune.music.ui.graphics.ArtworkAtmosphere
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.core.model.AuthState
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
    authState: AuthState,
    atmosphere: ArtworkAtmosphere,
    useMockData: Boolean,
    libraryVersion: Long,
    bottomPadding: Dp,
    onMessage: (String) -> Unit,
    onRefreshProfile: () -> Unit,
    onOpenCollection: (CollectionKind, String, String, String, String?, Boolean, Boolean) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    LaunchedEffect(libraryVersion) {
        if (libraryVersion > 0L) viewModel.refresh()
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recents by viewModel.recentPlays.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var activePlaylistTab by remember { mutableIntStateOf(0) } // 0 = 创建, 1 = 收藏

    val signedIn = authState as? AuthState.SignedIn
    val likedHeroCover = recents.firstOrNull()?.song?.coverUrl
        ?: state.collectedPlaylists.firstOrNull()?.coverUrl
        ?: state.ownPlaylists.firstOrNull()?.coverUrl

    val ambientPrimary by animateColorAsState(atmosphere.primary, tween(900), label = "libAmb1")
    val ambientAccent by animateColorAsState(atmosphere.accent, tween(900), label = "libAmb2")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        // Dynamic cover-tinted Ambient Top Aurora Wash
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to ambientPrimary.copy(alpha = if (palette.isDark) 0.28f else 0.14f),
                        0.5f to ambientAccent.copy(alpha = if (palette.isDark) 0.10f else 0.05f),
                        1.0f to Color.Transparent,
                    )
                )
        )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item("lib_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "我的",
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.textPrimary,
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.surface.copy(alpha = if (palette.isDark) 0.72f else 0.86f))
                        .border(0.6.dp, palette.glassBorder, CircleShape)
                        .applePressable(pressedScale = 0.88f, onClick = onOpenSettings),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "设置", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Signature Frosted Profile Hero Card
        item("lib_profile") {
            val cardShape = RoundedCornerShape(24.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .shadow(if (palette.isDark) 12.dp else 8.dp, cardShape, ambientColor = ambientPrimary.copy(alpha = 0.25f))
                    .clip(cardShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                palette.surface.copy(alpha = if (palette.isDark) 0.86f else 0.96f),
                                ambientPrimary.copy(alpha = if (palette.isDark) 0.24f else 0.10f),
                            )
                        )
                    )
                    .border(0.8.dp, palette.glassBorder, cardShape)
                    .applePressable(pressedScale = 0.98f, onClick = onOpenAccount)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .shadow(8.dp, CircleShape, ambientColor = palette.accent.copy(alpha = 0.35f))
                        .clip(CircleShape)
                        .background(palette.surfaceElevated)
                        .border(
                            width = 1.6.dp,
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
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.accent, modifier = Modifier.size(30.dp))
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = signedIn?.user?.name ?: "点击登录 QQ 音乐",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (signedIn != null && !useMockData) Color(0xFF34D399) else palette.accent)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                signedIn != null && !useMockData -> "QQ 音乐 · 已同步账号"
                                useMockData -> "演示曲库模式 · 点击登录"
                                else -> "手机号验证码 / QQ / 微信扫码"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (signedIn != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceElevated.copy(alpha = 0.85f))
                            .border(0.6.dp, palette.glassBorder, CircleShape)
                            .applePressable(pressedScale = 0.86f) {
                                onRefreshProfile()
                                viewModel.refresh()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = "同步头像与资料", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Mathematically flush 3D Stacked "我喜欢" Hero Deck (never overflows horizontal margins!)
        item("lib_liked_deck") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(222.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                // Back layer 2 (peeking right 20dp, centered vertically)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, top = 18.dp, bottom = 18.dp)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF7B6CE6), Color(0xFF3E3170))))
                )
                // Mid layer 1 (peeking right 10dp, centered vertically)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 10.dp, top = 9.dp, bottom = 9.dp)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF8C6FB8), Color(0xFF28273F))))
                )
                // Foreground Hero Card
                val heroShape = RoundedCornerShape(26.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 20.dp)
                        .fillMaxSize()
                        .shadow(16.dp, heroShape, ambientColor = Color.Black.copy(alpha = 0.28f))
                        .clip(heroShape)
                        .background(Color(0xFF191C26))
                        .applePressable(pressedScale = 0.97f) {
                            onOpenCollection(
                                CollectionKind.LIKED,
                                "liked",
                                "我喜欢",
                                "${state.likedCount} 首歌曲",
                                likedHeroCover,
                                false,
                                false,
                            )
                        },
                ) {
                    OnduneArtwork(
                        url = likedHeroCover,
                        contentDescription = "我喜欢",
                        shape = heroShape,
                        borderWidth = 0.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.12f),
                                    0.52f to Color.Black.copy(alpha = 0.22f),
                                    1.0f to Color.Black.copy(alpha = 0.80f),
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "我喜欢",
                                style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                            )
                            Text(
                                text = "${state.likedCount} 首歌曲",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.84f),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .shadow(8.dp, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "打开我喜欢",
                                tint = Color(0xFF111318),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }
        }

        // Quick Pills (Recent Plays + Offline Cache)
        item("lib_quick_pills") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated)
                        .applePressable(pressedScale = 0.95f) {
                            onOpenCollection(
                                CollectionKind.RECENT,
                                "recent",
                                "最近播放",
                                "${recents.size} 首记录",
                                recents.firstOrNull()?.song?.coverUrl,
                                false,
                                false,
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("最近播放 · ${recents.size}", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated)
                        .applePressable(pressedScale = 0.95f, onClick = onOpenDownloads)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("离线缓存", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                }
            }
        }

        // "我的歌单" Section
        item("lib_playlists") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "我的歌单",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceElevated)
                            .applePressable(pressedScale = 0.88f) { showCreateDialog = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "新建歌单", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MusicOneTabPill(
                        label = "创建 ${state.ownPlaylists.size}",
                        selected = activePlaylistTab == 0,
                        onClick = { activePlaylistTab = 0 },
                        modifier = Modifier.weight(1f),
                    )
                    MusicOneTabPill(
                        label = "收藏 ${state.collectedPlaylists.size}",
                        selected = activePlaylistTab == 1,
                        onClick = { activePlaylistTab = 1 },
                        modifier = Modifier.weight(1f),
                    )
                }

                AnimatedContent(
                    targetState = activePlaylistTab,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                    label = "playlistTabSwitch",
                ) { tab ->
                    val itemsList = if (tab == 0) state.ownPlaylists else state.collectedPlaylists
                    if (itemsList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.surfaceElevated)
                                .applePressable { if (tab == 0) showCreateDialog = true }
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (tab == 0) "轻点创建一个专属歌单" else "暂无收藏歌单，去首页逛逛吧",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                            )
                        }
                    } else {
                        PlaylistTwoColumnGrid(
                            playlists = itemsList,
                            onOpen = { pl ->
                                onOpenCollection(
                                    CollectionKind.PLAYLIST,
                                    pl.id,
                                    pl.title,
                                    pl.description.ifBlank { "${pl.trackCount} 首" },
                                    pl.coverUrl,
                                    tab == 0,
                                    tab == 1,
                                )
                            },
                            onSecondaryAction = { pl ->
                                if (tab == 0) viewModel.deletePlaylist(pl, onMessage)
                                else viewModel.uncollectPlaylist(pl, onMessage)
                            },
                        )
                    }
                }
            }
        }

        if (state.collectedAlbums.isNotEmpty()) {
            item("lib_albums") {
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

        if (state.followedArtists.isNotEmpty()) {
            item("lib_artists") {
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
                                size = 94.dp,
                                isCircle = true,
                                onClick = { onOpenArtist(artist.mid) },
                            )
                        }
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
private fun MusicOneTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(21.dp))
            .background(if (selected) palette.primaryButtonBg else palette.surfaceElevated)
            .applePressable(pressedScale = 0.95f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) palette.primaryButtonFg else palette.textSecondary,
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
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxSize(),
                            )
                            IconButton(
                                onClick = { onSecondaryAction(playlist) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.42f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = if (playlist.isOwned) "删除歌单" else "取消收藏",
                                    tint = Color.White.copy(alpha = 0.92f),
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
                            text = "${playlist.trackCount} 首歌曲",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
