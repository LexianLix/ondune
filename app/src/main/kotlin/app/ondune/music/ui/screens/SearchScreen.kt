package app.ondune.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import app.ondune.music.ui.graphics.LiquidGlassCircleButton
import app.ondune.music.ui.graphics.LiquidGlassSurface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.SearchType
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.SongListRow
import app.ondune.music.ui.graphics.SourceBadge
import app.ondune.music.ui.state.CollectionKind
import app.ondune.music.ui.state.SearchViewModel
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    searchHistory: List<String>,
    currentSongMid: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onRecordSearch: (String) -> Unit,
    onRemoveSearchHistory: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onPlayQueue: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenCollection: (CollectionKind, String, String, String, String?, Boolean, Boolean) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    val keyboard = LocalSoftwareKeyboardController.current

    fun triggerSearch(q: String = state.query, type: SearchType = state.activeType) {
        val clean = q.trim()
        if (clean.isNotEmpty()) {
            onRecordSearch(clean)
            viewModel.submitSearch(clean, type)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 20.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidGlassCircleButton(onClick = onBack, size = 40.dp) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "搜索",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.textPrimary,
                )
            }
            Spacer(Modifier.height(14.dp))

            // Transparent Liquid Glass Rounded Search Pill
            LiquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (state.query.isEmpty()) {
                            Text(
                                text = "搜索歌曲、歌手或歌单",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = state.query,
                            onValueChange = viewModel::onQueryChanged,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                            cursorBrush = SolidColor(palette.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboard?.hide()
                                triggerSearch()
                            }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (state.query.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(palette.textTertiary.copy(alpha = 0.25f))
                                .applePressable { viewModel.clearQuery() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "清空", tint = palette.textPrimary, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        // Multi-Platform Source Filter + Segmented Tabs when results or submitted query exist
        if (state.submittedQuery.isNotBlank()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                val sources: List<Pair<AudioSource?, String>> = listOf(
                    null to "全部",
                    AudioSource.QQ_MUSIC to "QQ",
                    AudioSource.NETEASE to "网易云",
                    AudioSource.KUGOU to "酷狗",
                    AudioSource.KUWO to "酷我",
                    AudioSource.SUBSONIC to "私有云",
                    AudioSource.LOCAL to "本地",
                )
                items(sources) { (src, label) ->
                    val active = state.activeSource == src
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(14.dp),
                        accentTint = if (active) palette.accent else Color.Transparent,
                        modifier = Modifier.applePressable(pressedScale = 0.94f) {
                            keyboard?.hide()
                            viewModel.selectSource(src)
                        },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (active) palette.accent else palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 10.dp),
            ) {
                val visibleTypes = listOf(SearchType.SONG, SearchType.ALBUM, SearchType.ARTIST, SearchType.PLAYLIST)
                items(visibleTypes) { type ->
                    val active = type == state.activeType
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) palette.accent else palette.surfaceElevated)
                            .applePressable(pressedScale = 0.94f) {
                                keyboard?.hide()
                                viewModel.selectType(type)
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = type.label(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) Color.White else palette.textSecondary,
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .pointerInput(state.submittedQuery, state.activeType) {
                    if (state.submittedQuery.isBlank()) return@pointerInput
                    var dragSum = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragSum = 0f },
                        onDragEnd = {
                            val entries = SearchType.entries
                            val curIdx = entries.indexOf(state.activeType)
                            if (dragSum < -90f && curIdx < entries.lastIndex) {
                                keyboard?.hide()
                                viewModel.selectType(entries[curIdx + 1])
                            } else if (dragSum > 90f && curIdx > 0) {
                                keyboard?.hide()
                                viewModel.selectType(entries[curIdx - 1])
                            }
                            dragSum = 0f
                        },
                        onDragCancel = { dragSum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragSum += dragAmount },
                    )
                },
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            when {
                // Live Suggestions
                state.suggestions.isNotEmpty() && state.submittedQuery != state.query -> {
                    items(state.suggestions) { suggestion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .applePressable(pressedScale = 0.985f) {
                                    keyboard?.hide()
                                    triggerSearch(suggestion.text, suggestion.type ?: state.activeType)
                                }
                                .padding(horizontal = 20.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textTertiary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = suggestion.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Search History + Hot Keywords (Empty State)
                state.submittedQuery.isBlank() -> {
                    if (searchHistory.isNotEmpty()) {
                        item("search_history") {
                            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.History, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "最近搜索",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = palette.textPrimary,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .applePressable(onClick = onClearSearchHistory)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "清空", tint = palette.textTertiary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("清空", style = MaterialTheme.typography.labelMedium, color = palette.textTertiary)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    searchHistory.forEach { term ->
                                        LiquidGlassSurface(
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.applePressable(pressedScale = 0.94f) {
                                                keyboard?.hide()
                                                triggerSearch(term, SearchType.SONG)
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 13.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(text = term, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "删除",
                                                    tint = palette.textTertiary,
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .applePressable { onRemoveSearchHistory(term) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.hotKeywords.isNotEmpty()) {
                        item("hot_keywords") {
                            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                                Text(
                                    text = "热门搜索",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                                Spacer(Modifier.height(12.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    state.hotKeywords.forEach { hot ->
                                        LiquidGlassSurface(
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.applePressable(pressedScale = 0.94f) {
                                                keyboard?.hide()
                                                triggerSearch(hot.text, hot.type ?: SearchType.SONG)
                                            },
                                        ) {
                                            Text(
                                                text = hot.text,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = palette.textPrimary,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                state.searching -> {
                    item {
                        Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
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
                    val result = state.result
                    if (result != null) {
                        when (result.type) {
                            SearchType.SONG -> {
                                if (result.songs.isEmpty()) {
                                    item { EmptySearchHint() }
                                } else {
                                    itemsIndexed(result.songs, key = { idx, s -> "${s.mid}_$idx" }) { idx, song ->
                                        SongListRow(
                                            song = song,
                                            isCurrent = song.mid == currentSongMid,
                                            isPlaying = isPlaying,
                                            onClick = { onPlayQueue(result.songs, idx) },
                                            onMoreClick = { onSongMore(song) },
                                            showSourceBadge = true,
                                        )
                                    }
                                }
                            }

                            SearchType.ALBUM -> {
                                if (result.albums.isEmpty()) {
                                    item { EmptySearchHint() }
                                } else {
                                    items(result.albums, key = { it.mid }) { album ->
                                        SearchEntityRow(
                                            title = album.title,
                                            subtitle = album.artists.joinToString(" / ") { it.name }.ifBlank { "专辑" },
                                            coverUrl = album.coverUrl,
                                            isCircle = false,
                                            source = album.source,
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

                            SearchType.ARTIST -> {
                                if (result.artists.isEmpty()) {
                                    item { EmptySearchHint() }
                                } else {
                                    items(result.artists, key = { it.mid }) { artist ->
                                        SearchEntityRow(
                                            title = artist.name,
                                            subtitle = "艺人",
                                            coverUrl = artist.coverUrl,
                                            isCircle = true,
                                            source = artist.source,
                                            onClick = { onOpenArtist(artist.mid) },
                                        )
                                    }
                                }
                            }

                            SearchType.PLAYLIST -> {
                                if (result.playlists.isEmpty()) {
                                    item { EmptySearchHint() }
                                } else {
                                    items(result.playlists, key = { it.id }) { pl ->
                                        SearchEntityRow(
                                            title = pl.title,
                                            subtitle = pl.description.ifBlank { "${pl.trackCount} 首曲目" },
                                            coverUrl = pl.coverUrl,
                                            isCircle = false,
                                            source = pl.source,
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

                            SearchType.LYRIC -> {
                                if (result.lyricHits.isEmpty()) {
                                    item { EmptySearchHint() }
                                } else {
                                    itemsIndexed(result.lyricHits, key = { idx, hit -> "${hit.song.mid}_$idx" }) { idx, hit ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 6.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(palette.surface)
                                                .border(0.5.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                                                .applePressable(pressedScale = 0.98f) {
                                                    onPlayQueue(result.lyricHits.map { it.song }, idx)
                                                }
                                                .padding(14.dp),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                OnduneArtwork(
                                                    url = hit.song.coverUrl,
                                                    contentDescription = hit.song.title,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.size(40.dp),
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = hit.song.title,
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = palette.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = hit.song.artistLine,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = palette.textSecondary,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = hit.excerpt,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.textSecondary,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (result.nextPage != null) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                    if (state.loadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                    } else {
                                        TextButton(onClick = viewModel::loadMore) {
                                            Text("加载更多结果", color = palette.accent)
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
}

@Composable
private fun SearchEntityRow(
    title: String,
    subtitle: String,
    coverUrl: String?,
    isCircle: Boolean,
    source: AudioSource = AudioSource.QQ_MUSIC,
    onClick: () -> Unit,
) {
    val palette = OnduneColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .applePressable(pressedScale = 0.985f, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OnduneArtwork(
            url = coverUrl,
            contentDescription = title,
            shape = if (isCircle) CircleShape else RoundedCornerShape(10.dp),
            modifier = Modifier.size(52.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SourceBadge(source = source)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EmptySearchHint() {
    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        Text("未找到相关结果", style = MaterialTheme.typography.bodyMedium, color = OnduneColors.current.textSecondary)
    }
}

private fun SearchType.label(): String = when (this) {
    SearchType.SONG -> "单曲"
    SearchType.ALBUM -> "专辑"
    SearchType.ARTIST -> "歌手"
    SearchType.PLAYLIST -> "歌单"
    SearchType.LYRIC -> "歌词"
}
