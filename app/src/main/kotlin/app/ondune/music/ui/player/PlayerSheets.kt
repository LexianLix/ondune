package app.ondune.music.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import app.ondune.music.core.player.DspTelemetry
import app.ondune.music.core.player.EqualizerPreset
import app.ondune.music.ui.graphics.OnduneArtwork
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
                modifier = Modifier.padding(top = 2.dp, bottom = 14.dp),
            )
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
    onToggleLoudnessLeveling: (Boolean) -> Unit,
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
    var showCustomEq by remember(playback.equalizerPreset) {
        mutableStateOf(playback.equalizerPreset == OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID)
    }
    var localGains by remember(customEqGains) {
        mutableStateOf(if (customEqGains.size == 10) customEqGains else List(10) { 0f })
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
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "32-bit DSP 音效与定时",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = if (dspTelemetry.bitPerfectPassthrough) {
                            "Bit-Perfect 原声直通 · 零失真"
                        } else {
                            "35ms 零爆音切档 · -0.3dBFS 透明软限幅"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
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
                        text = "智能响度均衡 (LUFS -14 dB)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = if (dspTelemetry.loudnessLeveling) {
                            val gainSign = if (dspTelemetry.appliedGainDb >= 0f) "+" else ""
                            "实时 ${String.format(Locale.US, "%.1f", dspTelemetry.measuredLufs)} LUFS · 补偿 $gainSign${String.format(Locale.US, "%.1f", dspTelemetry.appliedGainDb)} dB"
                        } else {
                            "自动平衡不同曲目音量落差，切歌不刺耳"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (dspTelemetry.loudnessLeveling) palette.accent else palette.textSecondary,
                    )
                }
                Switch(
                    checked = dspTelemetry.loudnessLeveling,
                    onCheckedChange = onToggleLoudnessLeveling,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = palette.accent,
                    ),
                )
            }

            // Headphone Disconnect Anti-Leak Guard + Auto-Resume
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
                        text = "耳机重连自动续播",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "拔出耳机默认零延迟防漏音暂停；开启后重连自动柔滑渐入续播",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (playback.headphoneAutoResume) palette.accent else palette.textSecondary,
                    )
                }
                Switch(
                    checked = playback.headphoneAutoResume,
                    onCheckedChange = onToggleHeadphoneAutoResume,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = palette.accent,
                    ),
                )
            }

            // Skip Silence (Long-Form Podcast / Audiobook Optimization)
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
                        text = "跳过静音 (Skip Silence)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "播客 / 听书自动略过空白停顿，收听更高效",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (playback.skipSilence) palette.accent else palette.textSecondary,
                    )
                }
                Switch(
                    checked = playback.skipSilence,
                    onCheckedChange = onToggleSkipSilence,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = palette.accent,
                    ),
                )
            }

            // True Smooth Crossfade (0..8s)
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

            // Audio-Reactive AGSL Vinyl & Aurora intensity
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("流体黑胶与极光音频律动", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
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

            // 32-bit Native DSP Equalizer Presets + 10-Band Custom Parametric EQ
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("原生 DSP 均衡器", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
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

                if (showCustomEq) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.surfaceElevated)
                            .border(0.6.dp, palette.glassBorder, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Headphone Quick Curves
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
                                        localGains = curve
                                        onUpdateCustomEqGains(curve)
                                    },
                                )
                            }
                        }

                        // Real-time Smooth Parametric Frequency Response Curve Preview
                        val accentColor = palette.accent
                        val dividerColor = palette.divider
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surface),
                        ) {
                            val w = size.width
                            val h = size.height
                            val midY = h * 0.5f
                            drawLine(dividerColor, Offset(0f, midY), Offset(w, midY), strokeWidth = 1f)
                            val pts = localGains.mapIndexed { i, db ->
                                val x = (i.toFloat() / 9f) * (w - 28f) + 14f
                                val y = midY - (db.coerceIn(-12f, 12f) / 12f) * (h * 0.40f)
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
                                    listOf(accentColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.02f)),
                                ),
                            )
                            drawPath(
                                path = strokePath,
                                color = accentColor,
                                style = Stroke(width = 3.5f, cap = StrokeCap.Round),
                            )
                            pts.forEach { pt ->
                                drawCircle(accentColor, radius = 4.5f, center = pt)
                            }
                        }

                        // Compact 10-Band Frequency Sliders
                        OnduneDspAudioProcessor.CUSTOM_BAND_LABELS.forEachIndexed { idx, freqLabel ->
                            val db = localGains.getOrElse(idx) { 0f }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "${freqLabel}Hz",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textSecondary,
                                    modifier = Modifier.width(42.dp),
                                )
                                Slider(
                                    value = db,
                                    onValueChange = { v ->
                                        val next = localGains.toMutableList().also { it[idx] = v }
                                        localGains = next
                                    },
                                    onValueChangeFinished = {
                                        onUpdateCustomEqGains(localGains)
                                    },
                                    valueRange = -12f..12f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = palette.accent,
                                        activeTrackColor = palette.accent,
                                    ),
                                    modifier = Modifier.weight(1f).height(30.dp),
                                )
                                Text(
                                    text = String.format(Locale.US, "%+.0f", db),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (kotlin.math.abs(db) > 0.4f) palette.accent else palette.textTertiary,
                                    modifier = Modifier.width(30.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Playback Speed
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("播放倍速", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    speeds.forEach { spd ->
                        val active = kotlin.math.abs(playback.speed - spd) < 0.01f
                        SheetOptionChip(
                            label = "${spd}x",
                            active = active,
                            onClick = { onSelectSpeed(spd) },
                        )
                    }
                }
            }

            // Sleep Timer (Minutes + Episode Count for Audiobooks/Podcasts)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val remain = playback.sleepRemainingMs
                val epsLeft = playback.sleepEpisodesRemaining
                Text(
                    text = when {
                        epsLeft > 0 -> "睡眠定时（播完接下来 $epsLeft 集后停止）"
                        playback.sleepEndOfTrack -> "睡眠定时（本集/本首播完后停止）"
                        remain != null -> "睡眠定时（剩余 ${formatDurationMs(remain)}）"
                        else -> "睡眠定时"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    timerOptions.forEach { (mins, label) ->
                        val active = (mins == null && remain == null && !playback.sleepEndOfTrack && epsLeft <= 0)
                        SheetOptionChip(
                            label = label,
                            active = active,
                            onClick = { onSelectSleepTimer(mins?.times(60_000L)) },
                        )
                    }
                    listOf(1 to "播完本集", 2 to "播完 2 集", 3 to "播完 3 集").forEach { (epCount, label) ->
                        val active = epsLeft == epCount || (epCount == 1 && playback.sleepEndOfTrack && epsLeft <= 0)
                        SheetOptionChip(
                            label = label,
                            active = active,
                            onClick = { onSelectSleepEpisodes(if (active) 0 else epCount) },
                        )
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
