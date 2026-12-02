package app.ondune.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.ContentKind
import app.ondune.music.core.model.PodcastDirectoryItem
import app.ondune.music.core.model.PodcastFeed
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.EditorialSectionHeader
import app.ondune.music.ui.graphics.LiquidGlassSurface
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.SongListRow
import app.ondune.music.ui.graphics.SourceBadge
import app.ondune.music.ui.state.CollectionKind
import app.ondune.music.ui.state.HomeUiState
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable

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
    var showRssDialog by remember { mutableStateOf(false) }
    var showOpmlDialog by remember { mutableStateOf(false) }

    val podcastFeeds = remember(feeds) { feeds.filter { it.contentKind == ContentKind.PODCAST } }
    val latestEpisodes = remember(podcastFeeds) {
        podcastFeeds.flatMap { it.episodes.take(4) }.sortedByDescending { it.publishedAtMs }.take(12)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Podcast Directory Search + RSS / OPML Quick Actions
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                accentTint = Color(0xFFA855F7),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFFA855F7), modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchInput.isEmpty()) {
                            Text(
                                text = "搜索全网播客（声东击西、知行小酒馆、科技…）",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchInput,
                            onValueChange = { searchInput = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                            cursorBrush = SolidColor(Color(0xFFA855F7)),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboard?.hide()
                                onSearchDirectory(searchInput)
                            }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchInput.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "清空",
                            tint = palette.textTertiary,
                            modifier = Modifier
                                .size(18.dp)
                                .applePressable {
                                    searchInput = ""
                                    onSearchDirectory("")
                                },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PodcastActionPill(
                    icon = Icons.Rounded.RssFeed,
                    label = "RSS / 小宇宙",
                    accent = Color(0xFFA855F7),
                    onClick = { showRssDialog = true },
                    modifier = Modifier.weight(1.25f),
                )
                PodcastActionPill(
                    icon = Icons.Rounded.FileDownload,
                    label = "OPML 导入",
                    accent = Color(0xFF38BDF8),
                    onClick = { showOpmlDialog = true },
                    modifier = Modifier.weight(1f),
                )
                PodcastActionPill(
                    icon = Icons.Rounded.FileUpload,
                    label = "导出",
                    accent = Color(0xFF34D399),
                    onClick = {
                        val xml = onExportOpml()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Ondune Podcasts OPML", xml))
                        onMessage("已复制 ${podcastFeeds.size} 档播客 OPML 到剪贴板")
                    },
                    modifier = Modifier.weight(0.75f),
                )
            }
        }

        if (state.podcastBusy || state.podcastSearching) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFFA855F7))
                Text(
                    text = if (state.podcastSearching) "正在检索全球播客目录…" else "正在解析订阅源与单集列表…",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        // Podcast Directory Search Results
        if (state.podcastSearchResults.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSectionHeader(title = "播客搜索结果", subtitle = "轻点一键订阅并加载全部单集")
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

        // Subscribed Podcasts
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EditorialSectionHeader(
                title = "我的播客订阅",
                subtitle = if (podcastFeeds.isEmpty()) "支持 RSS / 小宇宙链接 / OPML 批量迁移" else "已订阅 ${podcastFeeds.size} 档节目",
            )
            if (podcastFeeds.isEmpty()) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    accentTint = Color(0xFFA855F7),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Podcasts, contentDescription = null, tint = Color(0xFFA855F7))
                            Text(
                                text = "开始你的沉浸式播客体验",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                            )
                        }
                        Text(
                            text = "直接在上方搜索播客名称，或点击「RSS / 小宇宙」粘贴任意 RSS 订阅源 / 小宇宙单集链接；播放时支持跳过静音、±15s 步进、3.0x 倍速与章节直达。",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    podcastFeeds.forEach { feed ->
                        SubscribedFeedCard(
                            feed = feed,
                            accent = Color(0xFFA855F7),
                            onOpen = { onOpenFeed(feed) },
                            onRefresh = { onRefreshFeed(feed.id) },
                            onRemove = { onUnsubscribeFeed(feed.id, feed.title) },
                        )
                    }
                }
            }
        }

        // Latest Episodes from Subscribed Podcasts
        if (latestEpisodes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorialSectionHeader(title = "最新单集", subtitle = "轻点即播 · 自动记录续播进度")
                latestEpisodes.forEachIndexed { idx, ep ->
                    SongListRow(
                        song = ep,
                        isCurrent = ep.mid == currentSongMid,
                        isPlaying = isPlaying,
                        onClick = { onPlayEpisodes(latestEpisodes, idx) },
                        onMoreClick = { onSongMore(ep) },
                        showSourceBadge = true,
                    )
                }
            }
        }
    }

    if (showRssDialog) {
        var rssInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRssDialog = false },
            title = { Text("订阅播客 RSS / 小宇宙") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "粘贴任意标准播客 RSS 链接，或直接粘贴小宇宙 App 分享的单集/节目文案。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                    OutlinedTextField(
                        value = rssInput,
                        onValueChange = { rssInput = it },
                        placeholder = { Text("https://... 或小宇宙分享链接") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isNotBlank()) rssInput = clip else onMessage("剪贴板为空")
                        },
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("从剪贴板粘贴")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = rssInput.isNotBlank(),
                    onClick = {
                        onSubscribeUrl(rssInput)
                        showRssDialog = false
                    },
                ) { Text("立即订阅") }
            },
            dismissButton = {
                TextButton(onClick = { showRssDialog = false }) { Text("取消") }
            },
        )
    }

    if (showOpmlDialog) {
        var opmlInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showOpmlDialog = false },
            title = { Text("批量导入 OPML 订阅") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "粘贴从 Pocket Casts / AntennaPod / Apple Podcasts 导出的 OPML XML 文本，将自动并发拉取订阅列表。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                    OutlinedTextField(
                        value = opmlInput,
                        onValueChange = { opmlInput = it },
                        placeholder = { Text("<opml version=\"2.0\">...</opml>") },
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isNotBlank()) opmlInput = clip else onMessage("剪贴板为空")
                        },
                    ) { Text("粘贴剪贴板 OPML") }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = opmlInput.isNotBlank(),
                    onClick = {
                        onImportOpml(opmlInput)
                        showOpmlDialog = false
                    },
                ) { Text("开始导入") }
            },
            dismissButton = {
                TextButton(onClick = { showOpmlDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
fun AudiobookChannelSection(
    state: HomeUiState,
    feeds: List<PodcastFeed>,
    onEnsureHotLoaded: () -> Unit,
    onSearchXimalaya: (String) -> Unit,
    onOpenOrSubscribeAlbum: (PodcastDirectoryItem) -> Unit,
    onOpenFeed: (PodcastFeed) -> Unit,
    onRefreshFeed: (String) -> Unit,
    onUnsubscribeFeed: (String, String) -> Unit,
    onOpenAccount: () -> Unit,
) {
    val palette = OnduneColors.current
    val keyboard = LocalSoftwareKeyboardController.current
    var searchInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onEnsureHotLoaded()
    }

    val audiobookFeeds = remember(feeds) { feeds.filter { it.contentKind == ContentKind.AUDIOBOOK } }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Ximalaya Search Bar + Account Shortcut
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                accentTint = Color(0xFFF97316),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFFF97316), modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchInput.isEmpty()) {
                            Text(
                                text = "搜索喜马拉雅有声书、相声、评书、历史专栏…",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchInput,
                            onValueChange = { searchInput = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                            cursorBrush = SolidColor(Color(0xFFF97316)),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboard?.hide()
                                onSearchXimalaya(searchInput)
                            }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchInput.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "清空",
                            tint = palette.textTertiary,
                            modifier = Modifier
                                .size(18.dp)
                                .applePressable {
                                    searchInput = ""
                                    onSearchXimalaya("")
                                },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PodcastActionPill(
                    icon = Icons.Rounded.Headphones,
                    label = "管理喜马拉雅账号",
                    accent = Color(0xFFF97316),
                    onClick = onOpenAccount,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (state.ximalayaLoading || state.podcastBusy) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFFF97316))
                Text(
                    text = "正在拉取喜马拉雅有声书专辑…",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        // My Bookshelf (Subscribed Ximalaya Albums)
        if (audiobookFeeds.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialSectionHeader(title = "我的听书书架", subtitle = "已加入 ${audiobookFeeds.size} 部有声专辑 · 自动断点续播")
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    audiobookFeeds.forEach { feed ->
                        SubscribedFeedCard(
                            feed = feed,
                            accent = Color(0xFFF97316),
                            onOpen = { onOpenFeed(feed) },
                            onRefresh = { onRefreshFeed(feed.id) },
                            onRemove = { onUnsubscribeFeed(feed.id, feed.title) },
                        )
                    }
                }
            }
        }

        // Search Results or Hot Audiobooks
        val listToShow = state.ximalayaSearchResults.ifEmpty { state.ximalayaHot }
        if (listToShow.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSectionHeader(
                    title = if (state.ximalayaSearchResults.isNotEmpty()) "喜马拉雅搜索结果" else "热门有声书推荐",
                    subtitle = "轻点加入书架并浏览全部章节",
                )
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listToShow.forEach { item ->
                        DirectoryResultCard(
                            item = item,
                            actionLabel = "收听",
                            accent = Color(0xFFF97316),
                            onAction = { onOpenOrSubscribeAlbum(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PodcastActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(15.dp),
        accentTint = accent,
        modifier = modifier
            .height(40.dp)
            .applePressable(pressedScale = 0.94f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SourceBadge(source = item.source)
                    Text(
                        text = listOf(item.author, item.genre).filter { it.isNotBlank() }.joinToString(" · "),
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
                    .background(accent.copy(alpha = 0.16f))
                    .border(0.6.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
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

@Composable
private fun SubscribedFeedCard(
    feed: PodcastFeed,
    accent: Color,
    onOpen: () -> Unit,
    onRefresh: () -> Unit,
    onRemove: () -> Unit,
) {
    val palette = OnduneColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        accentTint = accent,
        modifier = Modifier
            .fillMaxWidth()
            .applePressable(pressedScale = 0.97f, onClick = onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OnduneArtwork(
                url = feed.coverUrl,
                contentDescription = feed.title,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(62.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = feed.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SourceBadge(source = feed.source)
                    Text(
                        text = "${feed.episodes.size} 集" + if (feed.author.isNotBlank()) " · ${feed.author}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceElevated)
                        .applePressable(pressedScale = 0.88f, onClick = onRefresh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceElevated)
                        .applePressable(pressedScale = 0.88f, onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "取消订阅", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
