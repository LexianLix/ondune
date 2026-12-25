package app.ondune.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import app.ondune.music.ui.graphics.SourceBadge
import app.ondune.music.ui.player.ListeningReportPosterDialog
import app.ondune.music.ui.player.computeListeningStats
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.graphics.EditorialSectionHeader
import app.ondune.music.ui.graphics.LiquidGlassCircleButton
import app.ondune.music.ui.graphics.LiquidGlassSurface
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.SquareCoverCard
import app.ondune.music.ui.state.CollectionKind
import app.ondune.music.ui.state.LibraryViewModel
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable

/**
 * Brand-new Editorial Profile + Asymmetric Liquid Glass Bento Library Screen.
 */
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    authState: AuthState,
    netEaseAuthState: AuthState = AuthState.SignedOut,
    atmosphere: ArtworkAtmosphere,
    useMockData: Boolean,
    libraryVersion: Long,
    bottomPadding: Dp,
    onMessage: (String) -> Unit,
    onRefreshProfile: () -> Unit,
    onOpenCollection: (CollectionKind, String, String, String, String?, Boolean, Boolean) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenCdShelf: () -> Unit = {},
    onOpenAccount: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    LaunchedEffect(libraryVersion) {
        if (libraryVersion > 0L) viewModel.refresh()
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recents by viewModel.recentPlays.collectAsStateWithLifecycle()
    val localSongs by viewModel.localAudioSongs.collectAsStateWithLifecycle()
    val localScanning by viewModel.localScanning.collectAsStateWithLifecycle()
    val subsonicState by viewModel.subsonicState.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showAddChooser by remember { mutableStateOf(false) }
    var showListeningReport by remember { mutableStateOf(false) }
    var pendingRemovePlaylist by remember { mutableStateOf<Playlist?>(null) }
    var activePlaylistTab by remember { mutableIntStateOf(0) } // 0 = 创建, 1 = 收藏

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val openLocalAudioCollection = {
        onOpenCollection(
            CollectionKind.LOCAL_AUDIO,
            "local_audio",
            "本地无损曲库",
            "${localSongs.size} 首本机音频",
            localSongs.firstOrNull()?.coverUrl,
            false,
            false,
        )
    }
    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.scanLocalAudio { count ->
                onMessage(if (count > 0) "已扫描到 $count 首本地音频" else "未在本机发现音频文件")
                openLocalAudioCollection()
            }
        } else {
            onMessage("需要音频存储读取权限以扫描本机 FLAC / MP3 曲库")
        }
    }

    val signedIn = authState as? AuthState.SignedIn
    val neSignedIn = netEaseAuthState as? AuthState.SignedIn
    val displayUser = signedIn?.user ?: neSignedIn?.user
    val likedHeroCover = recents.firstOrNull()?.song?.coverUrl
        ?: state.collectedPlaylists.firstOrNull()?.coverUrl
        ?: state.ownPlaylists.firstOrNull()?.coverUrl
    val ambientAccent by animateColorAsState(atmosphere.accent, tween(900), label = "libAmb")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Unified Clean Profile Header: Avatar + Name left, Settings Orb right (zero duplicate rows!)
        item("lib_profile_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .applePressable(pressedScale = 0.98f, onClick = onOpenAccount)
                        .padding(end = 12.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceElevated)
                            .border(
                                width = 1.6.dp,
                                brush = Brush.linearGradient(listOf(palette.accent, ambientAccent)),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (displayUser != null && !displayUser.avatarUrl.isNullOrBlank()) {
                            OnduneArtwork(
                                url = displayUser.avatarUrl,
                                contentDescription = displayUser.name,
                                shape = CircleShape,
                                borderWidth = 0.dp,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.accent, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayUser?.name ?: "登录账号",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp, fontWeight = FontWeight.ExtraBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (displayUser == null) {
                            Text(
                                text = "QQ / 网易云 / 酷狗 / 酷我 / 喜马拉雅",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                LiquidGlassCircleButton(
                    onClick = onOpenSettings,
                    size = 40.dp,
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "设置", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Asymmetric Bento Hub: Left Tall "我喜欢" Full-Bleed Card + Right Stacked Recent & Offline Glass Cards
        item("lib_bento_hub") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(210.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Left Tall "我喜欢" Hero Card (crisp uniform 20dp architectural radius)
                val heroShape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .weight(1.16f)
                        .fillMaxSize()
                        .shadow(12.dp, heroShape, ambientColor = Color.Black.copy(alpha = 0.20f))
                        .clip(heroShape)
                        .background(Color(0xFF14161D))
                        .applePressable(pressedScale = 0.96f) {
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
                                    0.0f to Color.Black.copy(alpha = 0.14f),
                                    0.52f to Color.Black.copy(alpha = 0.24f),
                                    1.0f to Color.Black.copy(alpha = 0.84f),
                                )
                            )
                    )
                    LiquidGlassSurface(
                        shape = CircleShape,
                        darkGlass = true,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .size(34.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color(0xFFFF5A79), modifier = Modifier.size(18.dp))
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "我喜欢",
                                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp, fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                            )
                            Text(
                                text = "${state.likedCount} 首歌曲",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.84f),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .shadow(6.dp, CircleShape)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "打开我喜欢",
                                tint = Color(0xFF111318),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                // Right Stacked 2 Unified Monochrome Architectural Cards (zero rainbow macaron soup!)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val cardShape = RoundedCornerShape(18.dp)
                    // Recent Plays Card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(palette.surface)
                            .border(0.6.dp, palette.divider, cardShape)
                            .applePressable(pressedScale = 0.96f) {
                                onOpenCollection(
                                    CollectionKind.RECENT,
                                    "recent",
                                    "最近播放",
                                    "${recents.size} 首记录",
                                    recents.firstOrNull()?.song?.coverUrl,
                                    false,
                                    false,
                                )
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.height(6.dp))
                                Text("最近播放", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                                Text("${recents.size} 首", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                            recents.firstOrNull()?.song?.coverUrl?.let { url ->
                                OnduneArtwork(
                                    url = url,
                                    contentDescription = null,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(46.dp),
                                )
                            }
                        }
                    }

                    // Offline Cache Card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(palette.surface)
                            .border(0.6.dp, palette.divider, cardShape)
                            .applePressable(pressedScale = 0.96f, onClick = onOpenDownloads),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.height(6.dp))
                                Text("离线缓存", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                                Text("本地免流量", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Local Lossless Library + Navidrome/OpenSubsonic Private Cloud (unified monochrome architecture!)
        item("lib_local_and_cloud") {
            val tileShape = RoundedCornerShape(18.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(tileShape)
                        .background(palette.surface)
                        .border(0.6.dp, palette.divider, tileShape)
                        .applePressable(pressedScale = 0.96f) {
                            val hasPerm = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                if (localSongs.isEmpty()) {
                                    viewModel.scanLocalAudio { count ->
                                        onMessage(if (count > 0) "已扫描到 $count 首本地音频" else "未发现本地音频文件")
                                        openLocalAudioCollection()
                                    }
                                } else {
                                    openLocalAudioCollection()
                                }
                            } else {
                                audioPermLauncher.launch(audioPermission)
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surfaceElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("本地无损", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                            Text(
                                text = when {
                                    localScanning -> "扫描中…"
                                    localSongs.isNotEmpty() -> "${localSongs.size} 首本机曲目"
                                    else -> "扫描 FLAC / MP3"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                val subSignedIn = subsonicState as? AuthState.SignedIn
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(tileShape)
                        .background(palette.surface)
                        .border(0.6.dp, palette.divider, tileShape)
                        .applePressable(pressedScale = 0.96f) {
                            if (subSignedIn != null) {
                                onOpenCollection(
                                    CollectionKind.SUBSONIC_ALL,
                                    "subsonic_all",
                                    "私有云曲库",
                                    subSignedIn.user.name,
                                    null,
                                    false,
                                    false,
                                )
                            } else {
                                onOpenAccount()
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surfaceElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("私有云", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                            Text(
                                text = if (subSignedIn != null) "Navidrome 已连" else "连接 Navidrome",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Restrained "听歌印记" Listening Stats + 1-Tap 1080P Vinyl Monthly Poster Card
        if (recents.isNotEmpty()) {
            item("lib_listening_stats") {
                val stats = remember(recents) { computeListeningStats(recents) }
                val statsShape = RoundedCornerShape(18.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(statsShape)
                        .background(palette.surface)
                        .border(0.6.dp, palette.divider, statsShape)
                        .applePressable(pressedScale = 0.98f) { showListeningReport = true },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.accentSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = palette.accent, modifier = Modifier.size(19.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "听歌印记 · 累计 ${stats.totalMinutes} 分钟",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "最常陪伴 ${stats.favoriteArtist} · 轻点生成黑胶月报海报",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // "我的歌单" Bento Section with HorizontalPager swipeable Created ↔ Collected tabs!
        item("lib_playlists") {
            val plPagerState = rememberPagerState(initialPage = activePlaylistTab, pageCount = { 2 })
            val plScope = rememberCoroutineScope()
            LaunchedEffect(plPagerState.currentPage) {
                activePlaylistTab = plPagerState.currentPage
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "歌单",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                    )
                    LiquidGlassCircleButton(
                        onClick = { showAddChooser = true },
                        size = 36.dp,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "新建或导入歌单", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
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
                        selected = plPagerState.currentPage == 0,
                        onClick = { plScope.launch { plPagerState.animateScrollToPage(0) } },
                        modifier = Modifier.weight(1f),
                    )
                    MusicOneTabPill(
                        label = "收藏 ${state.collectedPlaylists.size}",
                        selected = plPagerState.currentPage == 1,
                        onClick = { plScope.launch { plPagerState.animateScrollToPage(1) } },
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalPager(
                    state = plPagerState,
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) { tab ->
                    val list = if (tab == 0) state.ownPlaylists else state.collectedPlaylists
                    if (list.isEmpty()) {
                        val emptyShape = RoundedCornerShape(18.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .clip(emptyShape)
                                .background(palette.surface)
                                .border(0.6.dp, palette.divider, emptyShape)
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = if (tab == 0) "还没有自建歌单" else "还没有收藏歌单",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                            )
                            if (tab == 0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(palette.primaryButtonBg)
                                            .applePressable(pressedScale = 0.95f) { showCreateDialog = true }
                                            .padding(horizontal = 16.dp, vertical = 9.dp),
                                    ) {
                                        Text(
                                            text = "新建歌单",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.primaryButtonFg,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(palette.surfaceElevated)
                                            .applePressable(pressedScale = 0.95f) { showImportDialog = true }
                                            .padding(horizontal = 16.dp, vertical = 9.dp),
                                    ) {
                                        Text(
                                            text = "导入外链歌单",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.textPrimary,
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "在首页发现喜欢的歌单后，点击收藏即可同步到这里",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    } else {
                        PlaylistTwoColumnGrid(
                            playlists = list,
                            onOpen = { pl ->
                                onOpenCollection(
                                    CollectionKind.PLAYLIST,
                                    pl.id,
                                    pl.title,
                                    pl.description.ifBlank { "${pl.trackCount} 首" },
                                    pl.coverUrl,
                                    pl.isOwned,
                                    pl.isCollected,
                                )
                            },
                            onSecondaryAction = { pl -> pendingRemovePlaylist = pl },
                        )
                    }
                }
            }
        }

        // Collected Albums
        if (state.collectedAlbums.isNotEmpty()) {
            item("lib_albums") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditorialSectionHeader(title = "收藏专辑", subtitle = "${state.collectedAlbums.size} 张")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(state.collectedAlbums, key = { it.mid }) { album ->
                            SquareCoverCard(
                                title = album.title,
                                subtitle = album.artists.joinToString(" / ") { it.name },
                                coverUrl = album.coverUrl,
                                size = 144.dp,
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
            item("lib_artists") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditorialSectionHeader(title = "关注歌手", subtitle = "${state.followedArtists.size} 位")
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

    if (showListeningReport) {
        ListeningReportPosterDialog(
            recents = recents,
            userName = displayUser?.name ?: "音潋乐迷",
            onDismiss = { showListeningReport = false },
            onMessage = onMessage,
        )
    }

    if (showAddChooser) {
        AlertDialog(
            onDismissRequest = { showAddChooser = false },
            title = { Text("添加歌单") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            showAddChooser = false
                            showCreateDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("新建空白歌单") }
                    TextButton(
                        onClick = {
                            showAddChooser = false
                            showImportDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("导入 QQ / 网易云 / 酷狗 / 酷我歌单") }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddChooser = false }) { Text("取消") }
            },
        )
    }

    val toRemove = pendingRemovePlaylist
    if (toRemove != null) {
        AlertDialog(
            onDismissRequest = { pendingRemovePlaylist = null },
            title = { Text(if (toRemove.isOwned) "删除歌单" else "取消收藏") },
            text = { Text("确定${if (toRemove.isOwned) "删除" else "取消收藏"}「${toRemove.title}」吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (toRemove.isOwned) viewModel.deletePlaylist(toRemove, onMessage)
                        else viewModel.uncollectPlaylist(toRemove, onMessage)
                        pendingRemovePlaylist = null
                    },
                ) { Text("确定", color = Color(0xFFFF453A)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemovePlaylist = null }) { Text("取消") }
            },
        )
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

    if (showImportDialog) {
        var shareInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { if (!state.importing) showImportDialog = false },
            title = { Text("跨平台歌单导入") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "支持粘贴 QQ 音乐、网易云音乐、酷狗音乐、酷我音乐 的歌单分享链接或完整分享文案，导入后生成混源歌单并可直接播放。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                    OutlinedTextField(
                        value = shareInput,
                        onValueChange = { shareInput = it },
                        placeholder = { Text("粘贴分享文案或 https://... 链接") },
                        maxLines = 4,
                        enabled = !state.importing,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            enabled = !state.importing,
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                if (clip.isNotBlank()) {
                                    shareInput = clip
                                } else {
                                    onMessage("剪贴板为空")
                                }
                            },
                        ) { Text("从剪贴板粘贴") }
                        if (state.importing) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text("正在解析导入…", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.importing && shareInput.isNotBlank(),
                    onClick = {
                        viewModel.importPlaylistFromShare(shareInput) { msg ->
                            onMessage(msg)
                            if (msg.startsWith("已成功导入")) {
                                showImportDialog = false
                            }
                        }
                    },
                ) { Text("开始导入") }
            },
            dismissButton = {
                TextButton(
                    enabled = !state.importing,
                    onClick = { showImportDialog = false },
                ) { Text("取消") }
            },
        )
    }
}

@Composable
private fun LibraryStatPill(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = palette.textPrimary,
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }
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
    if (selected) {
        Box(
            modifier = modifier
                .height(42.dp)
                .clip(RoundedCornerShape(21.dp))
                .background(palette.primaryButtonBg)
                .applePressable(pressedScale = 0.95f, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.primaryButtonFg,
            )
        }
    } else {
        LiquidGlassSurface(
            shape = RoundedCornerShape(21.dp),
            modifier = modifier
                .height(42.dp)
                .applePressable(pressedScale = 0.95f, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textSecondary,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistTwoColumnGrid(
    playlists: List<Playlist>,
    onOpen: (Playlist) -> Unit,
    onSecondaryAction: (Playlist) -> Unit,
) {
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    val coverGradients = listOf(
        listOf(Color(0xFF4F46E5), Color(0xFF9333EA)),
        listOf(Color(0xFF0D9488), Color(0xFF2563EB)),
        listOf(Color(0xFFE11D48), Color(0xFFF59E0B)),
        listOf(Color(0xFF2563EB), Color(0xFF7C3AED)),
    )
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        playlists.chunked(2).forEachIndexed { rowIndex, rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowItems.forEachIndexed { colIndex, playlist ->
                    val grad = coverGradients[(rowIndex * 2 + colIndex) % coverGradients.size]
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onOpen(playlist) },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSecondaryAction(playlist)
                                },
                            ),
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                                if (!playlist.coverUrl.isNullOrBlank()) {
                                    OnduneArtwork(
                                        url = playlist.coverUrl,
                                        contentDescription = playlist.title,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Brush.linearGradient(grad)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(40.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = playlist.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 3.dp),
                            )
                            Row(
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (playlist.source != app.ondune.music.core.model.AudioSource.QQ_MUSIC) {
                                    SourceBadge(source = playlist.source)
                                }
                                Text(
                                    text = "${playlist.trackCount} 首",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
