package app.ondune.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.pointerInput
import app.ondune.music.ui.theme.OnduneEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import app.ondune.music.core.player.OnduneDspAudioProcessor
import app.ondune.music.ui.theme.AudioReactiveMode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.Song
import app.ondune.music.core.player.AutoEqCatalog
import app.ondune.music.core.player.DspTelemetry
import app.ondune.music.core.player.EqualizerPreset
import app.ondune.music.ui.graphics.ElasticEqFader
import app.ondune.music.ui.graphics.HapticRotaryDial
import app.ondune.music.ui.graphics.LiquidOpticsToggle
import app.ondune.music.ui.graphics.OnduneArtwork
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import app.ondune.music.ui.state.CommentsUiState
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import app.ondune.music.ui.theme.detailLabel
import app.ondune.music.ui.theme.formatDurationMs
import app.ondune.music.ui.theme.shortLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongActionSheet(
    song: Song,
    isLiked: Boolean,
    ownedPlaylists: List<Playlist>,
    showRemoveFromPlaylist: Boolean = false,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: (Playlist) -> Unit,
    onCreatePlaylistAndAdd: (String) -> Unit,
    onDownload: (AudioQuality) -> Unit,
    onOpenComments: () -> Unit,
    onGoToArtist: ((String) -> Unit)? = null,
    onGoToAlbum: ((String, String, String?) -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
) {
    val palette = OnduneColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showDownloadPicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OnduneArtwork(
                    url = song.coverUrl,
                    contentDescription = song.title,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(52.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.artistLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = palette.divider, thickness = 0.5.dp)
            Spacer(Modifier.height(6.dp))

            when {
                showPlaylistPicker -> {
                    Text(
                        text = "收藏到我的歌单",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textSecondary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    ActionSheetRow(
                        icon = Icons.Rounded.Add,
                        label = "新建歌单并加入",
                        tint = palette.accent,
                        onClick = { showCreateDialog = true },
                    )
                    ownedPlaylists.forEach { playlist ->
                        ActionSheetRow(
                            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            label = "${playlist.title} (${playlist.trackCount})",
                            onClick = {
                                onAddToPlaylist(playlist)
                                onDismiss()
                            },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                showDownloadPicker -> {
                    Text(
                        text = "选择离线缓存音质（密文缓存）",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textSecondary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    AudioQuality.entries.forEach { quality ->
                        val available = quality in song.availableQualities
                        ActionSheetRow(
                            icon = Icons.Rounded.Download,
                            label = quality.detailLabel + if (!available) "（可能受限）" else "",
                            tint = if (available) palette.textPrimary else palette.textTertiary,
                            onClick = {
                                onDownload(quality)
                                onDismiss()
                            },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                else -> {
                    ActionSheetRow(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        label = "下一首播放",
                        onClick = {
                            onPlayNext()
                            onDismiss()
                        },
                    )
                    ActionSheetRow(
                        icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        label = if (isLiked) "取消喜欢" else "喜欢这首歌",
                        tint = if (isLiked) palette.accent else palette.textPrimary,
                        onClick = {
                            onToggleLike()
                            onDismiss()
                        },
                    )
                    ActionSheetRow(
                        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        label = "添加到歌单",
                        onClick = { showPlaylistPicker = true },
                    )
                    ActionSheetRow(
                        icon = Icons.Rounded.Download,
                        label = "离线缓存",
                        onClick = { showDownloadPicker = true },
                    )
                    ActionSheetRow(
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        label = "查看精彩评论",
                        onClick = {
                            onDismiss()
                            onOpenComments()
                        },
                    )
                    val firstArtist = song.artists.firstOrNull()
                    if (firstArtist != null && onGoToArtist != null) {
                        ActionSheetRow(
                            icon = Icons.Rounded.Person,
                            label = "前往歌手：${firstArtist.name}",
                            onClick = {
                                onDismiss()
                                onGoToArtist(firstArtist.mid)
                            },
                        )
                    }
                    val album = song.album
                    if (album != null && onGoToAlbum != null) {
                        ActionSheetRow(
                            icon = Icons.Rounded.Album,
                            label = "前往专辑：${album.title}",
                            onClick = {
                                onDismiss()
                                onGoToAlbum(album.mid, album.title, album.coverUrl ?: song.coverUrl)
                            },
                        )
                    }
                    if (showRemoveFromPlaylist && onRemoveFromPlaylist != null) {
                        ActionSheetRow(
                            icon = Icons.Rounded.DeleteOutline,
                            label = "从此歌单移除",
                            tint = Color(0xFFFF453A),
                            onClick = {
                                onRemoveFromPlaylist()
                                onDismiss()
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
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
                    placeholder = { Text("输入歌单名称") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (title.isNotBlank()) {
                            onCreatePlaylistAndAdd(title.trim())
                            showCreateDialog = false
                            onDismiss()
                        }
                    },
                ) { Text("创建并加入") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun ActionSheetRow(
    icon: ImageVector,
    label: String,
    tint: Color = OnduneColors.current.textPrimary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .applePressable(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QualityPickerSheet(
    currentQuality: AudioQuality,
    actualQuality: AudioQuality? = null,
    availableQualities: Set<AudioQuality>,
    onSelect: (AudioQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = OnduneColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            Text(
                text = "播放音质",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
            )
            Text(
                text = "遵循当前账号真实会员权益，切音质自动保留播放进度",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
            )
            if (actualQuality != null) {
                val downgraded = actualQuality != currentQuality
                val statusColor = if (downgraded) Color(0xFFD97706) else Color(0xFF16A34A)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusColor.copy(alpha = 0.12f))
                        .border(0.6.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = if (downgraded) {
                            "当前实际流：${actualQuality.shortLabel}（平台因账号权限自动降级，未实际输出 ${currentQuality.shortLabel}）"
                        } else {
                            "当前实际流：${actualQuality.shortLabel} · 已真实生效"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = statusColor,
                    )
                }
            }
            AudioQuality.entries.forEach { quality ->
                val selected = quality == currentQuality
                val supported = quality in availableQualities
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) palette.accentSoft else Color.Transparent)
                        .applePressable(pressedScale = 0.98f, onClick = {
                            onSelect(quality)
                            onDismiss()
                        })
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = quality.shortLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) palette.accent else palette.textPrimary,
                        )
                        Text(
                            text = quality.detailLabel + if (!supported) " · 需账号授权" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = "已选", tint = palette.accent)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AudioFxSheet(
    playback: PlaybackState,
    presets: List<EqualizerPreset>,
    dspTelemetry: DspTelemetry,
    customEqGains: List<Float> = List(10) { 0f },
    audioReactiveMode: AudioReactiveMode = AudioReactiveMode.SUBTLE,
    onSelectSpeed: (Float) -> Unit,
    onSelectSleepTimer: (Long?) -> Unit,
    onSelectEqualizer: (Int?) -> Unit,
    onUpdateCustomEqGains: (List<Float>) -> Unit = {},
    onSelectAutoEq: (String?) -> Unit = {},
    onToggleDeviceEqMemory: (Boolean) -> Unit = {},
    onToggleLoudnessLeveling: (Boolean) -> Unit,
    onSelectStereoWidth: (Float) -> Unit = {},
    onSelectBassBoostDb: (Float) -> Unit = {},
    onToggleCrossfeed: (Boolean) -> Unit = {},
    onDspBypassPreview: (Boolean) -> Unit = {},
    onSelectCrossfadeSeconds: (Int) -> Unit = {},
    onToggleHeadphoneAutoResume: (Boolean) -> Unit = {},
    onSelectAudioReactiveMode: (AudioReactiveMode) -> Unit = {},
    onToggleSkipSilence: (Boolean) -> Unit = {},
    onToggleSleepEndOfTrack: (Boolean) -> Unit = {},
    onSelectSleepEpisodes: (Int) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val palette = OnduneColors.current
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
    val timerOptions = listOf(null to "关闭", 15L to "15 分钟", 30L to "30 分钟", 45L to "45 分钟", 60L to "60 分钟")
    val crossfadeOptions = listOf(0 to "关闭", 2 to "2s", 4 to "4s", 6 to "6s", 8 to "8s")
    var fxTab by remember { mutableIntStateOf(0) } // 0 = 声场增强, 1 = 均衡器 EQ, 2 = 耳机与定时
    var showCustomEq by remember(playback.equalizerPreset) {
        mutableStateOf(playback.equalizerPreset == OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID)
    }
    var showAllAutoEq by remember { mutableStateOf(false) }
    var autoEqQuery by remember { mutableStateOf("") }
    var localGains by remember(customEqGains) {
        mutableStateOf(if (customEqGains.size == 10) customEqGains else List(10) { 0f })
    }
    val suggestedAutoEq = remember(playback.activeAudioDeviceName) {
        AutoEqCatalog.autoMatchDeviceName(playback.activeAudioDeviceName)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 650.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "32-bit DSP 调音台",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = when {
                            dspTelemetry.bypassPreview -> "A/B 对比中：当前正在试听未处理原声"
                            dspTelemetry.bitPerfectPassthrough -> "Bit-Perfect 原声直通 · ${dspTelemetry.sampleRateHz / 1000}kHz"
                            else -> "32-bit DSP 实时生效中 · ${dspTelemetry.sampleRateHz / 1000}kHz · 自动防削波"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (dspTelemetry.bypassPreview) Color(0xFFD97706)
                        else if (!dspTelemetry.bitPerfectPassthrough) palette.accent
                        else palette.textSecondary,
                    )
                }
                if (!dspTelemetry.bitPerfectPassthrough || dspTelemetry.bypassPreview) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (dspTelemetry.bypassPreview) Color(0xFFD97706).copy(alpha = 0.20f)
                                else palette.surfaceElevated
                            )
                            .border(
                                0.8.dp,
                                if (dspTelemetry.bypassPreview) Color(0xFFD97706) else palette.glassBorder,
                                RoundedCornerShape(999.dp),
                            )
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        onDspBypassPreview(true)
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            onDspBypassPreview(false)
                                        }
                                    },
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = if (dspTelemetry.bypassPreview) "松手恢复音效" else "按住听原声",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (dspTelemetry.bypassPreview) Color(0xFFD97706) else palette.textPrimary,
                        )
                    }
                }
            }

            // Clean 3-Tab Precision Console Switcher (eliminates endless 30-chip scroll wall!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceElevated)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("声场增强", "均衡器 EQ", "耳机与定时").forEachIndexed { idx, title ->
                    val active = fxTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (active) palette.primaryButtonBg else Color.Transparent)
                            .applePressable(pressedScale = 0.96f) { fxTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (active) palette.primaryButtonFg else palette.textSecondary,
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = fxTab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(240, easing = OnduneEasing.DrawerOut)) { (it * 0.16f * dir).toInt() } +
                        fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(tween(180, easing = OnduneEasing.ExpoOut)) { (-it * 0.10f * dir).toInt() } +
                            fadeOut(tween(120)))
                },
                label = "dspConsoleTab",
            ) { tab ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (tab) {
                        // TAB 0: Soundstage, Sub-Bass, Crossfeed, LUFS & Visual Reactivity
                        0 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(palette.surfaceElevated)
                                    .border(0.6.dp, palette.glassBorder, RoundedCornerShape(18.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                var widthSlider by remember(playback.stereoWidth) { mutableStateOf(playback.stereoWidth) }
                                var bassSlider by remember(playback.bassBoostDb) { mutableStateOf(playback.bassBoostDb) }

                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "立体声场宽度 (Mid/Side)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary,
                                        )
                                        Text(
                                            text = when {
                                                widthSlider > 1.35f -> "厅堂环绕 ${String.format(Locale.US, "%.2fx", widthSlider)}"
                                                widthSlider > 1.05f -> "宽广 ${String.format(Locale.US, "%.2fx", widthSlider)}"
                                                widthSlider < 0.92f -> "人声聚拢 ${String.format(Locale.US, "%.2fx", widthSlider)}"
                                                else -> "原声 1.00x"
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (kotlin.math.abs(widthSlider - 1f) > 0.04f) palette.accent else palette.textSecondary,
                                        )
                                    }
                                    Slider(
                                        value = widthSlider,
                                        onValueChange = {
                                            widthSlider = it
                                            onSelectStereoWidth(it)
                                        },
                                        valueRange = 0.50f..1.65f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = palette.accent,
                                            activeTrackColor = palette.accent,
                                            inactiveTrackColor = palette.divider,
                                        ),
                                    )
                                }

                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "超重低音冲击 (125Hz Sub-Bass)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary,
                                        )
                                        Text(
                                            text = if (bassSlider >= 0.25f) "+${String.format(Locale.US, "%.1f", bassSlider)} dB" else "关闭",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (bassSlider >= 0.25f) palette.accent else palette.textSecondary,
                                        )
                                    }
                                    Slider(
                                        value = bassSlider,
                                        onValueChange = {
                                            bassSlider = it
                                            onSelectBassBoostDb(it)
                                        },
                                        valueRange = 0f..10f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = palette.accent,
                                            activeTrackColor = palette.accent,
                                            inactiveTrackColor = palette.divider,
                                        ),
                                    )
                                }

                                HorizontalDivider(color = palette.divider, thickness = 0.5.dp)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text(
                                            text = "BS2B 耳机自然声场串扰 (Crossfeed)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary,
                                        )
                                        Text(
                                            text = "模拟近场音箱声波自然交汇，缓解戴耳机久听疲劳",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (playback.crossfeedEnabled) palette.accent else palette.textSecondary,
                                        )
                                    }
                                    LiquidOpticsToggle(
                                        checked = playback.crossfeedEnabled,
                                        onCheckedChange = onToggleCrossfeed,
                                        accentColor = palette.accent,
                                    )
                                }
                            }

                            // Smart LUFS Volume Leveling (ITU-R BS.1770-4)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.surfaceElevated)
                                    .border(0.5.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "智能响度均衡 (LUFS ${dspTelemetry.targetLufs.toInt()} dB)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary,
                                    )
                                    Text(
                                        text = if (dspTelemetry.loudnessLeveling) {
                                            val gainSign = if (dspTelemetry.appliedGainDb >= 0f) "+" else ""
                                            "实时 ${String.format(Locale.US, "%.1f", dspTelemetry.measuredLufs)} LUFS · 补偿 $gainSign${String.format(Locale.US, "%.1f", dspTelemetry.appliedGainDb)} dB"
                                        } else {
                                            "自动平衡不同曲目音量落差（音乐 -14 / 播客听书 -16 LUFS）"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (dspTelemetry.loudnessLeveling) palette.accent else palette.textSecondary,
                                    )
                                }
                                LiquidOpticsToggle(
                                    checked = dspTelemetry.loudnessLeveling,
                                    onCheckedChange = onToggleLoudnessLeveling,
                                    accentColor = palette.accent,
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("切歌淡入淡出 (Crossfade)", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    crossfadeOptions.forEach { (sec, label) ->
                                        SheetOptionChip(
                                            label = label,
                                            active = playback.crossfadeSeconds == sec,
                                            onClick = { onSelectCrossfadeSeconds(sec) },
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("视觉音频律动强度", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AudioReactiveMode.entries.forEach { mode ->
                                        SheetOptionChip(
                                            label = mode.label,
                                            active = audioReactiveMode == mode,
                                            onClick = { onSelectAudioReactiveMode(mode) },
                                        )
                                    }
                                }
                            }
                        }

                        // TAB 1: Presets + Dark OLED 10-Band Hardware Equalizer Console
                        1 -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("风格预设", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SheetOptionChip(
                                        label = "原声直通",
                                        active = playback.equalizerPreset == null && !showCustomEq,
                                        onClick = {
                                            showCustomEq = false
                                            onSelectEqualizer(null)
                                        },
                                    )
                                    presets.forEach { preset ->
                                        SheetOptionChip(
                                            label = preset.name,
                                            active = playback.equalizerPreset == preset.id && !showCustomEq,
                                            onClick = {
                                                showCustomEq = false
                                                onSelectEqualizer(preset.id)
                                            },
                                        )
                                    }
                                    SheetOptionChip(
                                        label = "自定义 10 段",
                                        active = showCustomEq || playback.equalizerPreset == OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID,
                                        onClick = {
                                            showCustomEq = true
                                            onUpdateCustomEqGains(localGains)
                                        },
                                    )
                                }

                                // Precision Dark Hardware Analyzer + 10-Band Elastic Faders
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(palette.surfaceElevated)
                                        .border(0.6.dp, palette.glassBorder, RoundedCornerShape(18.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(
                                            "AirPods 通透" to listOf(2.5f, 2.0f, 1.0f, 0f, -0.5f, 0.5f, 1.5f, 2.5f, 2.0f, 1.5f),
                                            "Sony 浑厚" to listOf(4.0f, 3.5f, 2.0f, 0.5f, -0.5f, 0f, 1.0f, 1.5f, 1.0f, 0.5f),
                                            "哈曼参考" to listOf(3.0f, 2.0f, 0.5f, -0.5f, 0f, 0.5f, 1.5f, 2.0f, 1.0f, 0f),
                                            "全部归零" to List(10) { 0f },
                                        ).forEach { (name, curve) ->
                                            SheetOptionChip(
                                                label = name,
                                                active = false,
                                                onClick = {
                                                    showCustomEq = true
                                                    localGains = curve
                                                    onUpdateCustomEqGains(curve)
                                                },
                                            )
                                        }
                                    }

                                    // Matte Dark OLED Frequency Response Scope with dB Grid
                                    val accentColor = palette.accent
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(98.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF0E1017))
                                            .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp)),
                                    ) {
                                        val w = size.width
                                        val h = size.height
                                        val midY = h * 0.5f
                                        listOf(0.22f, 0.50f, 0.78f).forEachIndexed { idx, f ->
                                            drawLine(
                                                color = Color.White.copy(alpha = if (idx == 1) 0.18f else 0.07f),
                                                start = Offset(0f, h * f),
                                                end = Offset(w, h * f),
                                                strokeWidth = if (idx == 1) 1.2f else 0.8f,
                                            )
                                        }
                                        val pts = localGains.mapIndexed { i, db ->
                                            val x = (i.toFloat() / 9f) * (w - 28f) + 14f
                                            val y = midY - (db.coerceIn(-12f, 12f) / 12f) * (h * 0.38f)
                                            Offset(x, y)
                                        }
                                        val strokePath = Path().apply {
                                            moveTo(pts.first().x, pts.first().y)
                                            for (i in 0 until pts.lastIndex) {
                                                val midX = (pts[i].x + pts[i + 1].x) * 0.5f
                                                cubicTo(midX, pts[i].y, midX, pts[i + 1].y, pts[i + 1].x, pts[i + 1].y)
                                            }
                                        }
                                        val fillPath = Path().apply {
                                            addPath(strokePath)
                                            lineTo(pts.last().x, h)
                                            lineTo(pts.first().x, h)
                                            close()
                                        }
                                        drawPath(
                                            path = fillPath,
                                            brush = Brush.verticalGradient(
                                                listOf(accentColor.copy(alpha = 0.36f), accentColor.copy(alpha = 0.02f)),
                                            ),
                                        )
                                        drawPath(
                                            path = strokePath,
                                            color = accentColor,
                                            style = Stroke(width = 3.5f, cap = StrokeCap.Round),
                                        )
                                        pts.forEach { pt ->
                                            drawCircle(Color.White, radius = 4.5f, center = pt)
                                            drawCircle(accentColor, radius = 3.0f, center = pt)
                                        }
                                    }

                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        itemsIndexed(OnduneDspAudioProcessor.CUSTOM_BAND_LABELS) { idx, freqLabel ->
                                            val db = localGains.getOrElse(idx) { 0f }
                                            ElasticEqFader(
                                                bandLabel = freqLabel,
                                                gainDb = db,
                                                accentColor = palette.accent,
                                                onGainChange = { v ->
                                                    showCustomEq = true
                                                    val next = localGains.toMutableList().also { it[idx] = v }
                                                    localGains = next
                                                    onUpdateCustomEqGains(next)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // TAB 2: AutoEQ Headphones, Device Memory, Speed & Sleep Timer
                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("AutoEQ 耳机频响校准", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
                                    TextButton(
                                        onClick = { showAllAutoEq = !showAllAutoEq },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) {
                                        Text(
                                            text = if (showAllAutoEq) "收起列表" else "全部 ${AutoEqCatalog.profiles.size} 款耳机",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.accent,
                                        )
                                    }
                                }
                                if (suggestedAutoEq != null && playback.activeAutoEqId != suggestedAutoEq.id) {
                                    SheetOptionChip(
                                        label = "一键匹配当前耳机：${suggestedAutoEq.displayName}",
                                        active = true,
                                        onClick = {
                                            localGains = suggestedAutoEq.gainsDb
                                            onSelectAutoEq(suggestedAutoEq.id)
                                        },
                                    )
                                }
                                if (showAllAutoEq) {
                                    OutlinedTextField(
                                        value = autoEqQuery,
                                        onValueChange = { autoEqQuery = it },
                                        placeholder = { Text("搜索品牌或型号（如 AirPods / Sony / 水月雨 / HD650）") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                val visibleProfiles = remember(showAllAutoEq, autoEqQuery) {
                                    if (showAllAutoEq) AutoEqCatalog.search(autoEqQuery)
                                    else AutoEqCatalog.profiles.take(6)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (playback.activeAutoEqId != null) {
                                        SheetOptionChip(
                                            label = "关闭校准",
                                            active = false,
                                            onClick = { onSelectAutoEq(null) },
                                        )
                                    }
                                    visibleProfiles.forEach { profile ->
                                        val active = playback.activeAutoEqId == profile.id
                                        SheetOptionChip(
                                            label = profile.displayName,
                                            active = active,
                                            onClick = {
                                                localGains = profile.gainsDb
                                                onSelectAutoEq(if (active) null else profile.id)
                                            },
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.surfaceElevated)
                                    .border(0.5.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "设备独立音效记忆 · ${playback.activeAudioDeviceName}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (playback.deviceEqMemoryEnabled) "蓝牙耳机重连自动切回专属 EQ" else "已关闭",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (playback.deviceEqMemoryEnabled) palette.accent else palette.textSecondary,
                                    )
                                }
                                LiquidOpticsToggle(
                                    checked = playback.deviceEqMemoryEnabled,
                                    onCheckedChange = onToggleDeviceEqMemory,
                                    accentColor = palette.accent,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.surfaceElevated)
                                    .border(0.5.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("耳机重连自动续播", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                                    Text("拔出防漏音暂停，重连柔滑渐入续播", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                                LiquidOpticsToggle(
                                    checked = playback.headphoneAutoResume,
                                    onCheckedChange = onToggleHeadphoneAutoResume,
                                    accentColor = palette.accent,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.surfaceElevated)
                                    .border(0.5.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("跳过静音 (Skip Silence)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                                    Text("播客 / 听书自动略过空白停顿", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                                LiquidOpticsToggle(
                                    checked = playback.skipSilence,
                                    onCheckedChange = onToggleSkipSilence,
                                    accentColor = palette.accent,
                                )
                            }

                            val speedIdx = speeds.indexOfFirst { kotlin.math.abs(playback.speed - it) < 0.04f }.coerceAtLeast(2)
                            HapticRotaryDial(
                                steps = speeds.map { "${it}x" },
                                selectedIndex = speedIdx,
                                onSelectIndex = { idx -> onSelectSpeed(speeds[idx]) },
                                label = "播放倍速 · 拨动刻度盘",
                                accentColor = palette.accent,
                            )

                            val sleepModes = listOf(
                                "关闭" to { onSelectSleepTimer(null) },
                                "15分" to { onSelectSleepTimer(15L * 60_000L) },
                                "30分" to { onSelectSleepTimer(30L * 60_000L) },
                                "45分" to { onSelectSleepTimer(45L * 60_000L) },
                                "60分" to { onSelectSleepTimer(60L * 60_000L) },
                                "1集" to { onSelectSleepEpisodes(1) },
                                "2集" to { onSelectSleepEpisodes(2) },
                                "3集" to { onSelectSleepEpisodes(3) },
                            )
                            val remain = playback.sleepRemainingMs
                            val epsLeft = playback.sleepEpisodesRemaining
                            val activeSleepIdx = when {
                                epsLeft == 1 || (playback.sleepEndOfTrack && epsLeft <= 0) -> 5
                                epsLeft == 2 -> 6
                                epsLeft >= 3 -> 7
                                remain != null -> when {
                                    remain <= 20 * 60_000L -> 1
                                    remain <= 35 * 60_000L -> 2
                                    remain <= 50 * 60_000L -> 3
                                    else -> 4
                                }
                                else -> 0
                            }
                            val sleepLabel = when {
                                epsLeft > 0 -> "睡眠定时 · 播完 $epsLeft 集后淡出停止"
                                playback.sleepEndOfTrack -> "睡眠定时 · 本集播完前 15 秒平滑淡出"
                                remain != null -> "睡眠定时 · 剩余 ${formatDurationMs(remain)}（15 秒平滑淡出）"
                                else -> "睡眠定时 · 拨动旋钮设定（支持 15 秒淡出）"
                            }
                            HapticRotaryDial(
                                steps = sleepModes.map { it.first },
                                selectedIndex = activeSleepIdx,
                                onSelectIndex = { idx -> sleepModes[idx].second() },
                                label = sleepLabel,
                                accentColor = palette.accent,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SheetOptionChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = OnduneColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) palette.accent else palette.surfaceElevated)
            .border(0.5.dp, if (active) palette.accent else palette.glassBorder, RoundedCornerShape(14.dp))
            .applePressable(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) Color.White else palette.textPrimary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(
    song: Song,
    state: CommentsUiState,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val palette = OnduneColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val commentPagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val scope = rememberCoroutineScope()

    val hotComments = remember(state.items) { state.items.sortedByDescending { it.likeCount } }
    val latestComments = remember(state.items) { state.items.sortedByDescending { it.publishedAtMs } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 660.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "精彩评论",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                        )
                        if (state.items.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.accentSoft)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "${state.items.size}+",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${song.title} · ${song.artistLine}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceElevated)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    listOf(0 to "热评", 1 to "最新").forEach { (idx, label) ->
                        val active = commentPagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (active) palette.primaryButtonBg else Color.Transparent)
                                .applePressable(pressedScale = 0.92f) {
                                    scope.launch { commentPagerState.animateScrollToPage(idx) }
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) palette.primaryButtonFg else palette.textSecondary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider, thickness = 0.5.dp)

            when {
                state.loading -> {
                    Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = palette.accent, strokeWidth = 2.4.dp)
                            Spacer(Modifier.height(12.dp))
                            Text("正在加载精彩评论…", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                    }
                }
                state.error != null -> {
                    Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 24.dp)) {
                            Text(state.error, color = palette.textSecondary, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(10.dp))
                            TextButton(onClick = onRetry) {
                                Text("重新加载评论", color = palette.accent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                state.items.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("这首歌暂时还没有评论", color = palette.textSecondary)
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = onRetry) {
                                Text("刷新看看", color = palette.accent)
                            }
                        }
                    }
                }
                else -> {
                    HorizontalPager(
                        state = commentPagerState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) { page ->
                        val pageComments = if (page == 0) hotComments else latestComments
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(pageComments, key = { "${page}_${it.id}" }) { comment ->
                            val cardShape = RoundedCornerShape(18.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(palette.surfaceElevated.copy(alpha = if (palette.isDark) 0.58f else 0.72f))
                                    .border(0.5.dp, palette.glassBorder, cardShape)
                                    .padding(14.dp),
                            ) {
                                OnduneArtwork(
                                    url = comment.author.avatarUrl,
                                    contentDescription = comment.author.name,
                                    shape = CircleShape,
                                    modifier = Modifier.size(38.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = comment.author.name,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (comment.likeCount >= 100) palette.accentSoft else palette.surface)
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ThumbUpOffAlt,
                                                contentDescription = null,
                                                tint = if (comment.likeCount >= 100) palette.accent else palette.textTertiary,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = comment.likeCount.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (comment.likeCount >= 100) palette.accent else palette.textTertiary,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = comment.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textPrimary,
                                    )
                                    if (comment.publishedAtMs > 0L) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = dateFormat.format(Date(comment.publishedAtMs)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textTertiary,
                                        )
                                    }
                                }
                            }
                        }
                        if (state.nextPage != null) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (state.loadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = palette.accent)
                                    } else {
                                        TextButton(onClick = onLoadMore) {
                                            Text("加载更多评论", color = palette.accent, fontWeight = FontWeight.SemiBold)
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
}
