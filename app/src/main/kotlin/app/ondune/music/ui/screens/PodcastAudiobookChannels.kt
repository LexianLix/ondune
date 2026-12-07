package app.ondune.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ondune.music.core.model.AudiobookProgress
import app.ondune.music.core.model.ContentKind
import app.ondune.music.core.model.PodcastDirectoryItem
import app.ondune.music.core.model.PodcastFeed
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.EditorialSectionHeader
import app.ondune.music.ui.graphics.LiquidGlassButton
import app.ondune.music.ui.graphics.LiquidGlassCircleButton
import app.ondune.music.ui.graphics.LiquidGlassSurface
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.SongListRow
import app.ondune.music.ui.state.HomeUiState
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.formatDurationMs

@Composable
fun PodcastChannelSection(
    state: HomeUiState,
    feeds: List<PodcastFeed>,
    currentSongMid: String?,
    isPlaying: Boolean,
    onSubscribeUrl: (String) -> Unit,
    onRefreshFeed: (String) -> Unit,
    onUnsubscribeFeed: (String, String) -> Unit,
    onImportOpml: (String) -> Unit,
    onExportOpml: () -> String,
    onSearchDirectory: (String) -> Unit,
    onPlayEpisodes: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenFeed: (PodcastFeed) -> Unit,
    onMessage: (String) -> Unit,
) {
    val palette = OnduneColors.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    var searchInput by remember { mutableStateOf("") }
    var showAddMenu by remember { mutableStateOf(false) }
    var showRssDialog by remember { mutableStateOf(false) }
    var showOpmlDialog by remember { mutableStateOf(false) }
    var activeFeedMenu by remember { mutableStateOf<PodcastFeed?>(null) }

    val podcastFeeds = remember(feeds) { feeds.filter { it.contentKind == ContentKind.PODCAST } }
    val latestEpisodes = remember(podcastFeeds) {
        podcastFeeds.flatMap { it.episodes.take(4) }.sortedByDescending { it.publishedAtMs }.take(12)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Single clean Search Bar + 1 compact "+" orb (zero extra pill rows!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MinimalChannelSearchBar(
                value = searchInput,
                placeholder = "搜索播客",
                accent = Color(0xFFA855F7),
                onValueChange = { searchInput = it },
                onClear = {
                    searchInput = ""
                    onSearchDirectory("")
                },
                onSearch = {
                    keyboard?.hide()
                    onSearchDirectory(searchInput)
                },
                modifier = Modifier.weight(1f),
            )
            LiquidGlassCircleButton(
                onClick = { showAddMenu = true },
                size = 44.dp,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "添加播客源", tint = palette.textPrimary, modifier = Modifier.size(21.dp))
            }
        }

        if (state.podcastBusy || state.podcastSearching) {
            Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(0xFFA855F7))
            }
        }

        if (state.podcastSearchResults.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSectionHeader(title = "搜索结果")
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    state.podcastSearchResults.forEach { item ->
                        DirectoryResultCard(
                            item = item,
                            actionLabel = "订阅",
                            accent = Color(0xFFA855F7),
                            onAction = { onSubscribeUrl(item.feedUrl) },
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EditorialSectionHeader(title = "订阅")
            if (podcastFeeds.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "搜索播客，或点右上角 + 添加 RSS / 小宇宙",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    podcastFeeds.forEach { feed ->
                        SubscribedFeedCard(
                            feed = feed,
                            onOpen = { onOpenFeed(feed) },
                            onLongPress = { activeFeedMenu = feed },
                        )
                    }
                }
            }
        }

        if (latestEpisodes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorialSectionHeader(title = "最新单集")
                latestEpisodes.forEachIndexed { idx, ep ->
                    SongListRow(
                        song = ep,
                        isCurrent = ep.mid == currentSongMid,
                        isPlaying = isPlaying,
                        onClick = { onPlayEpisodes(latestEpisodes, idx) },
                        onMoreClick = { onSongMore(ep) },
                        showSourceBadge = false,
                    )
                }
            }
        }
    }

    if (showAddMenu) {
        AlertDialog(
            onDismissRequest = { showAddMenu = false },
            title = { Text("添加播客") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            showAddMenu = false
                            showRssDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("粘贴 RSS / 小宇宙链接") }
                    TextButton(
                        onClick = {
                            showAddMenu = false
                            showOpmlDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("导入 OPML 订阅") }
                    if (podcastFeeds.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                showAddMenu = false
                                val xml = onExportOpml()
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Ondune Podcasts OPML", xml))
                                onMessage("已复制 OPML 到剪贴板")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("导出 OPML 到剪贴板") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddMenu = false }) { Text("取消") } },
        )
    }

    val menuFeed = activeFeedMenu
    if (menuFeed != null) {
        AlertDialog(
            onDismissRequest = { activeFeedMenu = null },
            title = { Text(menuFeed.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            activeFeedMenu = null
                            onRefreshFeed(menuFeed.id)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("刷新单集") }
                    TextButton(
                        onClick = {
                            activeFeedMenu = null
                            onUnsubscribeFeed(menuFeed.id, menuFeed.title)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("取消订阅", color = Color(0xFFFF453A)) }
                }
            },
            confirmButton = { TextButton(onClick = { activeFeedMenu = null }) { Text("关闭") } },
        )
    }

    if (showRssDialog) {
        var rssInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRssDialog = false },
            title = { Text("订阅 RSS / 小宇宙") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rssInput,
                        onValueChange = { rssInput = it },
                        placeholder = { Text("粘贴链接") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isNotBlank()) rssInput = clip else onMessage("剪贴板为空")
                        },
                    ) { Text("粘贴剪贴板") }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = rssInput.isNotBlank(),
                    onClick = {
                        onSubscribeUrl(rssInput)
                        showRssDialog = false
                    },
                ) { Text("订阅") }
            },
            dismissButton = { TextButton(onClick = { showRssDialog = false }) { Text("取消") } },
        )
    }

    if (showOpmlDialog) {
        var opmlInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showOpmlDialog = false },
            title = { Text("导入 OPML") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = opmlInput,
                        onValueChange = { opmlInput = it },
                        placeholder = { Text("粘贴 OPML XML") },
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isNotBlank()) opmlInput = clip else onMessage("剪贴板为空")
                        },
                    ) { Text("粘贴剪贴板") }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = opmlInput.isNotBlank(),
                    onClick = {
                        onImportOpml(opmlInput)
                        showOpmlDialog = false
                    },
                ) { Text("导入") }
            },
            dismissButton = { TextButton(onClick = { showOpmlDialog = false }) { Text("取消") } },
        )
    }
}

private val AUDIOBOOK_GENRES = listOf("全部", "玄幻", "悬疑", "都市", "历史", "广播剧")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AudiobookChannelSection(
    state: HomeUiState,
    feeds: List<PodcastFeed>,
    progressMap: Map<String, AudiobookProgress>,
    onEnsureHotLoaded: () -> Unit,
    onSelectGenre: (String) -> Unit,
    onSearchXimalaya: (String) -> Unit,
    onOpenAlbumPreview: (PodcastDirectoryItem) -> Unit,
    onToggleBookshelf: (PodcastDirectoryItem) -> Unit,
    onOpenFeed: (PodcastFeed) -> Unit,
    onRefreshFeed: (String) -> Unit,
    onUnsubscribeFeed: (String, String) -> Unit,
    onOpenAccount: () -> Unit,
) {
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    var searchInput by remember { mutableStateOf("") }
    var activeBookMenu by remember { mutableStateOf<PodcastFeed?>(null) }

    LaunchedEffect(Unit) {
        onEnsureHotLoaded()
    }

    val audiobookFeeds = remember(feeds) { feeds.filter { it.contentKind == ContentKind.AUDIOBOOK } }
    val shelfIds = remember(audiobookFeeds) { audiobookFeeds.map { it.id }.toSet() }
    val recentResumable = remember(progressMap, audiobookFeeds) {
        progressMap.values
            .filter { it.feedId.startsWith("xm_") && it.bookTitle.isNotBlank() }
            .sortedByDescending { it.updatedAtMs }
            .take(6)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // 1. Clean 44dp Search Bar
        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            MinimalChannelSearchBar(
                value = searchInput,
                placeholder = "搜索喜马拉雅有声书、作者、主播",
                accent = Color(0xFFF97316),
                onValueChange = { searchInput = it },
                onClear = {
                    searchInput = ""
                    onSearchXimalaya("")
                },
                onSearch = {
                    keyboard?.hide()
                    onSearchXimalaya(searchInput)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // 2. Genre Filter Pills (only when not actively searching)
        if (state.ximalayaSearchResults.isEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(AUDIOBOOK_GENRES, key = { it }) { genre ->
                    val selected = state.ximalayaGenre == genre
                    LiquidGlassButton(
                        onClick = { onSelectGenre(genre) },
                        height = 36.dp,
                        tinted = if (selected) Color(0xFFF97316) else null,
                    ) {
                        Text(
                            text = genre,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) Color(0xFFF97316) else palette.textPrimary,
                        )
                    }
                }
            }
        }

        // 3. Recently Listened Resume Banner (if any book has saved progress)
        if (recentResumable.isNotEmpty() && state.ximalayaSearchResults.isEmpty()) {
            val latest = recentResumable.first()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSectionHeader(title = "继续收听")
                LiquidGlassSurface(
                    shape = RoundedCornerShape(20.dp),
                    accentTint = Color(0xFFF97316),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .applePressable(pressedScale = 0.98f) {
                            onOpenAlbumPreview(
                                PodcastDirectoryItem(
                                    id = latest.feedId,
                                    title = latest.bookTitle,
                                    author = latest.trackTitle,
                                    coverUrl = latest.coverUrl,
                                    feedUrl = latest.feedId.removePrefix("xm_"),
                                    genre = "续听",
                                    source = app.ondune.music.core.model.AudioSource.XIMALAYA,
                                )
                            )
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OnduneArtwork(
                            url = latest.coverUrl,
                            contentDescription = latest.bookTitle,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(60.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = latest.bookTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = latest.trackTitle.ifBlank { "第 ${latest.episodeIndex + 1} 集" },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "已听到 ${formatDurationMs(latest.positionMs)}" +
                                    if (latest.durationMs > 0L) " / ${formatDurationMs(latest.durationMs)}" else "",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFF97316),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF97316)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "继续收听",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        // 4. Horizontal Bookshelf Carousel (explicitly added books only!)
        if (audiobookFeeds.isNotEmpty() && state.ximalayaSearchResults.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSectionHeader(title = "我的书架", subtitle = "${audiobookFeeds.size} 本 · 长按管理")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(audiobookFeeds, key = { it.id }) { feed ->
                        val prog = progressMap[feed.id]
                        Column(
                            modifier = Modifier
                                .width(114.dp)
                                .combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onOpenFeed(feed) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        activeBookMenu = feed
                                    },
                                ),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.86f)
                                    .clip(RoundedCornerShape(16.dp)),
                            ) {
                                OnduneArtwork(
                                    url = feed.coverUrl,
                                    contentDescription = feed.title,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                            )
                                        )
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = if (prog != null) "续听 · 第${prog.episodeIndex + 1}集" else "${feed.episodes.size} 集",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Text(
                                text = feed.title,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 5. Ximalaya Account Cloud Subscriptions (horizontal shelf when signed in)
        if (state.ximalayaMySubs.isNotEmpty() && state.ximalayaSearchResults.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSectionHeader(title = "我的喜马拉雅订阅", subtitle = "${state.ximalayaMySubs.size} 部")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.ximalayaMySubs, key = { it.id }) { item ->
                        Column(
                            modifier = Modifier
                                .width(114.dp)
                                .applePressable(pressedScale = 0.96f) { onOpenAlbumPreview(item) },
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OnduneArtwork(
                                url = item.coverUrl,
                                contentDescription = item.title,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.86f),
                            )
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (state.ximalayaLoading || state.podcastBusy) {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.2.dp, color = Color(0xFFF97316))
            }
        }

        // 6. Main Book Discovery / Genre / Search 2-Column Magazine Grid
        val listToShow = when {
            state.ximalayaSearchResults.isNotEmpty() -> state.ximalayaSearchResults
            state.ximalayaGenre != "全部" -> state.ximalayaGenreItems
            else -> state.ximalayaHot
        }
        val sectionTitle = when {
            state.ximalayaSearchResults.isNotEmpty() -> "搜索结果"
            state.ximalayaGenre != "全部" -> "${state.ximalayaGenre}精选"
            else -> "热门有声书"
        }

        if (listToShow.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialSectionHeader(
                    title = sectionTitle,
                    subtitle = "点击封面试听 · 右上角书签加入书架",
                )
                val rows = remember(listToShow) { listToShow.chunked(2) }
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { item ->
                                val inShelf = shelfIds.contains(item.id) || shelfIds.contains("xm_${item.feedUrl}")
                                AudiobookGridCard(
                                    item = item,
                                    inBookshelf = inShelf,
                                    onOpen = { onOpenAlbumPreview(item) },
                                    onToggleShelf = { onToggleBookshelf(item) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        } else if (!state.ximalayaLoading && !state.podcastBusy) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surface.copy(alpha = 0.65f))
                    .border(0.6.dp, palette.divider, RoundedCornerShape(20.dp))
                    .padding(horizontal = 20.dp, vertical = 26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = Color(0xFFF97316).copy(alpha = 0.8f),
                        modifier = Modifier.size(30.dp),
                    )
                    Text(
                        text = state.ximalayaError ?: "暂无喜马拉雅有声书推荐，可直接在上方搜索书名",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiquidGlassButton(
                            onClick = onEnsureHotLoaded,
                            height = 36.dp,
                            tinted = Color(0xFFF97316),
                        ) {
                            Text("重新加载", style = MaterialTheme.typography.labelMedium, color = Color(0xFFF97316), fontWeight = FontWeight.Bold)
                        }
                        LiquidGlassButton(
                            onClick = onOpenAccount,
                            height = 36.dp,
                        ) {
                            Text("喜马拉雅账号", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                        }
                    }
                }
            }
        }
    }

    val menuBook = activeBookMenu
    if (menuBook != null) {
        AlertDialog(
            onDismissRequest = { activeBookMenu = null },
            title = { Text(menuBook.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            activeBookMenu = null
                            onRefreshFeed(menuBook.id)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("刷新章节") }
                    TextButton(
                        onClick = {
                            activeBookMenu = null
                            onUnsubscribeFeed(menuBook.id, menuBook.title)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("移出书架", color = Color(0xFFFF453A)) }
                }
            },
            confirmButton = { TextButton(onClick = { activeBookMenu = null }) { Text("关闭") } },
        )
    }
}

@Composable
private fun AudiobookGridCard(
    item: PodcastDirectoryItem,
    inBookshelf: Boolean,
    onOpen: () -> Unit,
    onToggleShelf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface.copy(alpha = if (palette.isDark) 0.56f else 0.72f))
            .border(0.6.dp, palette.divider, RoundedCornerShape(18.dp))
            .applePressable(pressedScale = 0.97f, onClick = onOpen)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.92f)
                .clip(RoundedCornerShape(13.dp)),
        ) {
            OnduneArtwork(
                url = item.coverUrl,
                contentDescription = item.title,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxSize(),
            )
            // Subtle bottom genre tag
            if (item.genre.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.54f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = item.genre,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
            // Explicit top-right bookshelf bookmark button (separate from tapping book cover!)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (inBookshelf) Color(0xFFE66510) else Color.Black.copy(alpha = 0.44f))
                    .border(0.7.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .applePressable(pressedScale = 0.88f, onClick = onToggleShelf),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (inBookshelf) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = if (inBookshelf) "已在书架" else "加入书架",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp, lineHeight = 18.sp),
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.author.isNotBlank()) {
                Text(
                    text = item.author,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MinimalChannelSearchBar(
    value: String,
    placeholder: String,
    accent: Color,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.height(44.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (value.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "清空",
                    tint = palette.textTertiary,
                    modifier = Modifier
                        .size(18.dp)
                        .applePressable(onClick = onClear),
                )
            }
        }
    }
}

@Composable
private fun DirectoryResultCard(
    item: PodcastDirectoryItem,
    actionLabel: String,
    accent: Color,
    onAction: () -> Unit,
) {
    val palette = OnduneColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .applePressable(pressedScale = 0.97f, onClick = onAction),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OnduneArtwork(
                url = item.coverUrl,
                contentDescription = item.title,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(54.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.author.isNotBlank()) {
                    Text(
                        text = item.author,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(0.5.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SubscribedFeedCard(
    feed: PodcastFeed,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOpen,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OnduneArtwork(
                url = feed.coverUrl,
                contentDescription = feed.title,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = feed.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${feed.episodes.size} 集" + if (feed.author.isNotBlank()) " · ${feed.author}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
