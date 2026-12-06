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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ondune.music.core.model.ContentKind
import app.ondune.music.core.model.PodcastDirectoryItem
import app.ondune.music.core.model.PodcastFeed
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.EditorialSectionHeader
import app.ondune.music.ui.graphics.LiquidGlassCircleButton
import app.ondune.music.ui.graphics.LiquidGlassSurface
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.SongListRow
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

@Suppress("UNUSED_PARAMETER")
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
    val keyboard = LocalSoftwareKeyboardController.current
    var searchInput by remember { mutableStateOf("") }
    var activeBookMenu by remember { mutableStateOf<PodcastFeed?>(null) }

    LaunchedEffect(Unit) {
        onEnsureHotLoaded()
    }

    val audiobookFeeds = remember(feeds) { feeds.filter { it.contentKind == ContentKind.AUDIOBOOK } }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Single clean search bar (removed redundant account button & subtitles!)
        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            MinimalChannelSearchBar(
                value = searchInput,
                placeholder = "搜索喜马拉雅有声书",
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

        if (state.ximalayaLoading || state.podcastBusy) {
            Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(0xFFF97316))
            }
        }

        if (audiobookFeeds.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialSectionHeader(title = "书架")
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    audiobookFeeds.forEach { feed ->
                        SubscribedFeedCard(
                            feed = feed,
                            onOpen = { onOpenFeed(feed) },
                            onLongPress = { activeBookMenu = feed },
                        )
                    }
                }
            }
        }

        if (state.ximalayaMySubs.isNotEmpty() && state.ximalayaSearchResults.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSectionHeader(title = "我的喜马拉雅订阅", subtitle = "${state.ximalayaMySubs.size} 部")
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    state.ximalayaMySubs.forEach { item ->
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

        val listToShow = state.ximalayaSearchResults.ifEmpty { state.ximalayaHot }
        if (listToShow.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSectionHeader(title = if (state.ximalayaSearchResults.isNotEmpty()) "搜索结果" else "热门有声书")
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
        } else if (!state.ximalayaLoading && !state.podcastBusy && state.ximalayaMySubs.isEmpty()) {
            val palette = OnduneColors.current
            LiquidGlassSurface(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = state.ximalayaError ?: "暂无喜马拉雅有声书推荐，可直接在上方搜索书名",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                    TextButton(onClick = onEnsureHotLoaded) {
                        Text("重新加载热门有声书", color = Color(0xFFF97316))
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
