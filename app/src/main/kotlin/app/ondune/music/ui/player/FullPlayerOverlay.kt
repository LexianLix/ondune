package app.ondune.music.ui.player

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import app.ondune.music.ui.theme.OnduneEasing
import kotlin.math.absoluteValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Replay10
import app.ondune.music.core.model.ChapterMarker
import app.ondune.music.core.model.ContentKind
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.core.model.RepeatMode
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.AnimatedEqualizerBars
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.graphics.DynamicStatusIsland
import app.ondune.music.ui.graphics.FluidAuroraBackground
import app.ondune.music.ui.graphics.LiquidGlassButton
import app.ondune.music.ui.graphics.LiquidGlassRangeSlider
import app.ondune.music.ui.graphics.OdometerText
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.OnduneWaveformLensSlider
import app.ondune.music.ui.graphics.OnduneWaveformSlider
import app.ondune.music.ui.graphics.VoiceMatrixIndicator
import app.ondune.music.ui.graphics.liquidLensRefract
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Image
import app.ondune.music.ui.state.LyricsUiState
import app.ondune.music.ui.state.TranscriptUiState
import app.ondune.music.ui.theme.LyricAlignMode
import app.ondune.music.ui.theme.LyricFontScale
import app.ondune.music.ui.theme.MotionQuality
import app.ondune.music.ui.theme.OnduneSprings
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import app.ondune.music.ui.theme.formatDurationMs
import app.ondune.music.ui.theme.shortLabel
import app.ondune.music.ui.theme.toFriendlyMessage
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class FullPlayerPageMode { TURNTABLE, LYRICS, QUEUE }

/**
 * Ondune's SOLE signature FullPlayer (v0.6.0):
 * - Physical Album Sleeve + AGSL Metaball Translucent Liquid Vinyl + Mechanical Tonearm (Image 2)
 * - Full HorizontalPager swipe across 唱片 ↔ 歌词 ↔ 队列 (zero gesture conflict!)
 * - Exact FLIP coordinate TransformOrigin blooming directly out of the centered MiniPlayer cover
 * - Rich tactile micro-animations on every control + 1080P Lyric Poster Studio + Swipeable Queue
 */
@Composable
fun FullPlayerOverlay(
    visible: Boolean,
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    audioEnergyFlow: StateFlow<Float>,
    audioReactiveMultiplier: Float = 0.55f,
    isLiked: Boolean,
    atmosphere: ArtworkAtmosphere,
    miniCoverBounds: Rect?,
    lyricAlign: LyricAlignMode,
    lyricFontScale: LyricFontScale,
    motionQuality: MotionQuality,
    lyricsState: LyricsUiState,
    transcriptState: TranscriptUiState = TranscriptUiState(),
    lyricOffsetMs: Long,
    showTranslation: Boolean,
    showRomanization: Boolean,
    onDismiss: () -> Unit,
    onOpenCdShelf: () -> Unit,
    onMessage: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit = {},
    onToggleLike: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onOpenQualitySheet: () -> Unit,
    onOpenAudioFxSheet: () -> Unit,
    onOpenCommentsSheet: () -> Unit,
    onOpenMoreSheet: (Song) -> Unit,
    onNavigateArtist: (String) -> Unit,
    onToggleTranslation: () -> Unit,
    onToggleRomanization: () -> Unit,
    onCycleLyricAlign: () -> Unit,
    onCycleLyricFontScale: () -> Unit,
    onAdjustLyricOffset: (Long) -> Unit,
    onResetLyricOffset: () -> Unit,
    onRetryLyrics: () -> Unit,
    onDragProgressChanged: (Float) -> Unit = {},
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWpx = with(density) { configuration.screenWidthDp.dp.toPx() }.coerceAtLeast(1f)
    val screenHpx = with(density) { configuration.screenHeightDp.dp.toPx() }.coerceAtLeast(1f)

    val heroOrigin = remember(miniCoverBounds, screenWpx, screenHpx) {
        if (miniCoverBounds != null && miniCoverBounds.width > 4f) {
            val px = (miniCoverBounds.center.x / screenWpx).coerceIn(0.08f, 0.92f)
            val py = (miniCoverBounds.center.y / screenHpx).coerceIn(0.10f, 0.96f)
            TransformOrigin(px, py)
        } else {
            TransformOrigin(0.50f, 0.93f)
        }
    }

    AnimatedVisibility(
        visible = visible && playback.song != null,
        enter = scaleIn(
            initialScale = 0.24f,
            transformOrigin = heroOrigin,
            animationSpec = tween(330, easing = OnduneEasing.DrawerOut),
        ) + fadeIn(tween(200, easing = OnduneEasing.ExpoOut)),
        exit = scaleOut(
            targetScale = 0.24f,
            transformOrigin = heroOrigin,
            animationSpec = tween(260, easing = OnduneEasing.ExpoOut),
        ) + fadeOut(tween(180)),
    ) {
        val song = playback.song ?: return@AnimatedVisibility
        BackHandler(enabled = visible, onBack = onDismiss)

        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val pagerState = rememberPagerState(initialPage = 0, pageCount = { FullPlayerPageMode.entries.size })
        val dragOffsetY = remember { Animatable(0f) }
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        var posterInitialIndex by remember { mutableIntStateOf(-1) }

        LaunchedEffect(visible) {
            if (visible) {
                dragOffsetY.snapTo(0f)
                onDragProgressChanged(0f)
            }
        }

        // Zero-recomposition draw-time energy reader (prevents 30fps full-player recomposition!)
        val energyProvider: () -> Float = remember(audioEnergyFlow, playback.isPlaying, audioReactiveMultiplier) {
            { if (playback.isPlaying) (audioEnergyFlow.value * audioReactiveMultiplier).coerceIn(0f, 1.2f) else 0f }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val y = dragOffsetY.value
                    translationY = y
                    val s = 1f - (y / 2400f).coerceIn(0f, 0.11f)
                    scaleX = s
                    scaleY = s
                    if (y > 2f) {
                        shape = RoundedCornerShape((y / 14f).coerceIn(0f, 34f).dp)
                        clip = true
                    } else {
                        shape = RectangleShape
                        clip = false
                    }
                }
                .background(Color(0xFF1A1C21)),
        ) {
            // Studio matte-graphite backdrop softly breathing with cover colors (no dead haze offscreen pass!)
            Box(modifier = Modifier.fillMaxSize()) {
                FluidAuroraBackground(
                    atmosphere = atmosphere,
                    isPlaying = playback.isPlaying,
                    motionQuality = motionQuality,
                    audioEnergyProvider = energyProvider,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                0.0f to Color(0x2A181C26),
                                0.52f to Color(0x6E12151E),
                                1.0f to Color(0xB80B0D14),
                            ),
                        ),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .displayCutoutPadding(),
            ) {
                // Orderly 3-point borderless top bar (drag down on header to dismiss)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        if (dragOffsetY.value > 220f) {
                                            onDragProgressChanged(0f)
                                            onDismiss()
                                        } else {
                                            dragOffsetY.animateTo(0f, OnduneSprings.Snappy)
                                            onDragProgressChanged(0f)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        dragOffsetY.animateTo(0f, OnduneSprings.Snappy)
                                        onDragProgressChanged(0f)
                                    }
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                    scope.launch { dragOffsetY.snapTo(next) }
                                    onDragProgressChanged((next / 460f).coerceIn(0f, 1f))
                                },
                            )
                        },
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(3.5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.26f)),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            QuietIconAction(
                                icon = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "收起播放器",
                                tint = Color.White.copy(alpha = 0.86f),
                                iconSize = 28.dp,
                                onClick = onDismiss,
                            )

                            MinimalModeTabs(
                                current = FullPlayerPageMode.entries[pagerState.currentPage],
                                isLongForm = song.contentKind != ContentKind.MUSIC,
                                onSelect = { mode ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch { pagerState.animateScrollToPage(mode.ordinal) }
                                },
                            )

                            QuietIconAction(
                                icon = Icons.Rounded.Album,
                                contentDescription = "3D 唱片架",
                                tint = Color.White.copy(alpha = 0.86f),
                                iconSize = 22.dp,
                                onClick = onOpenCdShelf,
                            )
                        }
                    }
                }

                // Swipeable 3-page HorizontalPager: 唱片 ↔ 歌词 ↔ 队列 (with silky GPU depth parallax!)
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) { pageIndex ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val off = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                                val s = 1f - off * 0.055f
                                scaleX = s
                                scaleY = s
                                alpha = 1f - off * 0.28f
                            },
                    ) {
                    when (FullPlayerPageMode.entries[pageIndex]) {
                        FullPlayerPageMode.TURNTABLE -> {
                            if (isLandscape) {
                                LandscapeVinylStudioStage(
                                    song = song,
                                    playback = playback,
                                    positionMsFlow = positionMsFlow,
                                    isLiked = isLiked,
                                    atmosphere = atmosphere,
                                    lyricsState = lyricsState,
                                    lyricOffsetMs = lyricOffsetMs,
                                    showTranslation = showTranslation,
                                    showRomanization = showRomanization,
                                    lyricFontScale = lyricFontScale,
                                    richMotion = motionQuality == MotionQuality.RICH,
                                    audioEnergyProvider = energyProvider,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onSkipNext = onSkipNext,
                                    onSkipPrevious = onSkipPrevious,
                                    onSeekTo = onSeekTo,
                                    onSeekBy = onSeekBy,
                                    onToggleLike = onToggleLike,
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeat = onCycleRepeat,
                                    onOpenQualitySheet = onOpenQualitySheet,
                                    onOpenAudioFxSheet = onOpenAudioFxSheet,
                                    onOpenCommentsSheet = onOpenCommentsSheet,
                                    onOpenMoreSheet = { onOpenMoreSheet(song) },
                                    onToggleTranslation = onToggleTranslation,
                                    onToggleRomanization = onToggleRomanization,
                                    onCycleLyricAlign = onCycleLyricAlign,
                                    onCycleLyricFontScale = onCycleLyricFontScale,
                                    onAdjustLyricOffset = onAdjustLyricOffset,
                                    onResetLyricOffset = onResetLyricOffset,
                                    onOpenPoster = { idx -> posterInitialIndex = idx },
                                    onRetryLyrics = onRetryLyrics,
                                )
                            } else {
                                PortraitVinylStage(
                                    song = song,
                                    playback = playback,
                                    positionMsFlow = positionMsFlow,
                                    isLiked = isLiked,
                                    atmosphere = atmosphere,
                                    lyricsState = lyricsState,
                                    transcriptState = transcriptState,
                                    lyricOffsetMs = lyricOffsetMs,
                                    richMotion = motionQuality == MotionQuality.RICH,
                                    audioEnergyFlow = audioEnergyFlow,
                                    audioReactiveMultiplier = audioReactiveMultiplier,
                                    audioEnergyProvider = energyProvider,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onSkipNext = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSkipNext()
                                    },
                                    onSkipPrevious = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSkipPrevious()
                                    },
                                    onToggleLike = onToggleLike,
                                    onOpenLyrics = {
                                        scope.launch { pagerState.animateScrollToPage(FullPlayerPageMode.LYRICS.ordinal) }
                                    },
                                    onNavigateArtist = {
                                        song.artists.firstOrNull()?.mid?.let { mid ->
                                            onDismiss()
                                            onNavigateArtist(mid)
                                        }
                                    },
                                    onSeekTo = onSeekTo,
                                    onSeekBy = onSeekBy,
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeat = onCycleRepeat,
                                    onOpenQualitySheet = onOpenQualitySheet,
                                    onOpenAudioFxSheet = onOpenAudioFxSheet,
                                    onOpenCommentsSheet = onOpenCommentsSheet,
                                    onOpenMoreSheet = { onOpenMoreSheet(song) },
                                )
                            }
                        }

                        FullPlayerPageMode.LYRICS -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OnduneArtwork(
                                        url = song.coverUrl,
                                        contentDescription = song.title,
                                        shape = RoundedCornerShape(9.dp),
                                        borderWidth = 0.dp,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .applePressable(pressedScale = 0.90f) {
                                                scope.launch { pagerState.animateScrollToPage(FullPlayerPageMode.TURNTABLE.ordinal) }
                                            },
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                                        )
                                        Text(
                                            text = song.artistLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.65f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    AnimatedLikeHeartButton(
                                        liked = isLiked,
                                        onToggle = onToggleLike,
                                    )
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    if (song.contentKind != ContentKind.MUSIC) {
                                        ShowNotesAndChaptersView(
                                            song = song,
                                            transcriptState = transcriptState,
                                            positionMsFlow = positionMsFlow,
                                            onSeekTo = onSeekTo,
                                        )
                                    } else {
                                        AppleLyricsView(
                                            lyricsState = lyricsState,
                                            positionMsFlow = positionMsFlow,
                                            isPlaying = playback.isPlaying,
                                            playbackSpeed = playback.speed,
                                            lyricOffsetMs = lyricOffsetMs,
                                            showTranslation = showTranslation,
                                            showRomanization = showRomanization,
                                            motionQuality = motionQuality,
                                            lyricAlign = lyricAlign,
                                            lyricFontScale = lyricFontScale,
                                            onSeekTo = onSeekTo,
                                            onToggleTranslation = onToggleTranslation,
                                            onToggleRomanization = onToggleRomanization,
                                            onCycleAlign = onCycleLyricAlign,
                                            onCycleFontScale = onCycleLyricFontScale,
                                            onAdjustOffset = onAdjustLyricOffset,
                                            onResetOffset = onResetLyricOffset,
                                            onOpenPoster = { idx -> posterInitialIndex = idx },
                                            onRetry = onRetryLyrics,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }

                                BorderlessTransportDeck(
                                    playback = playback,
                                    positionMsFlow = positionMsFlow,
                                    compact = true,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onSkipNext = onSkipNext,
                                    onSkipPrevious = onSkipPrevious,
                                    onSeekTo = onSeekTo,
                                    onSeekBy = onSeekBy,
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeat = onCycleRepeat,
                                    onOpenQualitySheet = onOpenQualitySheet,
                                    onOpenAudioFxSheet = onOpenAudioFxSheet,
                                    onOpenCommentsSheet = onOpenCommentsSheet,
                                    onOpenMoreSheet = { onOpenMoreSheet(song) },
                                )
                            }
                        }

                        FullPlayerPageMode.QUEUE -> {
                            PlayerQueueView(
                                playback = playback,
                                onJumpToIndex = onJumpToQueueIndex,
                                onMove = onMoveQueueItem,
                                onRemove = onRemoveQueueItem,
                            )
                        }
                    }
                    }
                }
            }

            // 1080P Lyric Poster Studio Sheet
            val lyricLines = lyricsState.data?.lines.orEmpty()
            if (posterInitialIndex >= 0 && lyricLines.isNotEmpty()) {
                LyricPosterSheet(
                    song = song,
                    lines = lyricLines,
                    initialActiveIndex = posterInitialIndex,
                    atmosphere = atmosphere,
                    onMessage = onMessage,
                    onDismiss = { posterInitialIndex = -1 },
                )
            }
        }
    }
}

@Composable
private fun PortraitVinylStage(
    song: Song,
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    isLiked: Boolean,
    atmosphere: ArtworkAtmosphere,
    lyricsState: LyricsUiState,
    transcriptState: TranscriptUiState = TranscriptUiState(),
    lyricOffsetMs: Long,
    richMotion: Boolean,
    audioEnergyFlow: StateFlow<Float>,
    audioReactiveMultiplier: Float,
    audioEnergyProvider: () -> Float,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenLyrics: () -> Unit,
    onNavigateArtist: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit = {},
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onOpenAudioFxSheet: () -> Unit,
    onOpenCommentsSheet: () -> Unit,
    onOpenMoreSheet: () -> Unit,
) {
    // 0 = 液态黑胶, 1 = 悬浮封面, 2 = 透明机械卡带 + VU表
    var stageVisualMode by remember { mutableIntStateOf(0) }
    val islandMessage = when {
        transcriptState.loading -> "正在同步 AI 原文文稿…"
        playback.sleepEpisodesRemaining > 0 -> "睡眠定时 · 播完 ${playback.sleepEpisodesRemaining} 集后停止"
        playback.sleepRemainingMs != null -> "睡眠定时 · 剩余 ${formatDurationMs(playback.sleepRemainingMs ?: 0L)}"
        else -> null
    }
    val effectiveQualityLabel = (playback.actualQuality ?: playback.quality).shortLabel

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Dynamic Island strictly for active sleep timer / AI transcript (no duplicate fallback badge!)
        DynamicStatusIsland(
            text = islandMessage,
            accentColor = atmosphere.accent,
            isThinking = transcriptState.loading,
            icon = if (playback.sleepRemainingMs != null || playback.sleepEpisodesRemaining > 0) Icons.Rounded.Bedtime else Icons.Rounded.AutoAwesome,
            onClick = if (playback.sleepRemainingMs != null || playback.sleepEpisodesRemaining > 0) onOpenAudioFxSheet else null,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
        )

        Spacer(Modifier.weight(0.28f))

        // 3-Mode Collector Visual Stage: Liquid Vinyl <-> Floating Cover <-> Transparent Cassette + Analog VU
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedContent(
                targetState = stageVisualMode,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(300, easing = OnduneEasing.DrawerOut)) { (it * 0.14f * dir).toInt() } +
                        scaleIn(tween(300, easing = OnduneEasing.ExpoOut), initialScale = 0.92f) +
                        fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220, easing = OnduneEasing.ExpoOut)) { (-it * 0.10f * dir).toInt() } +
                            scaleOut(tween(220), targetScale = 0.94f) +
                            fadeOut(tween(160)))
                },
                label = "triModePlayerStageMorph",
            ) { mode ->
                when (mode) {
                    1 -> AppleFloatingCoverStage(
                        song = song,
                        atmosphere = atmosphere,
                        isPlaying = playback.isPlaying,
                        audioEnergyFlow = audioEnergyFlow,
                        audioReactiveMultiplier = audioReactiveMultiplier,
                        onTogglePlayPause = onTogglePlayPause,
                    )
                    2 -> TransparentCassetteDeckStage(
                        song = song,
                        atmosphere = atmosphere,
                        isPlaying = playback.isPlaying,
                        qualityLabel = effectiveQualityLabel,
                        positionMsFlow = positionMsFlow,
                        durationMs = playback.durationMs,
                        audioEnergyProvider = audioEnergyProvider,
                        onTogglePlayPause = onTogglePlayPause,
                    )
                    else -> LiquidVinylTurntableStage(
                        song = song,
                        atmosphere = atmosphere,
                        isPlaying = playback.isPlaying,
                        richMotion = richMotion,
                        audioEnergyProvider = audioEnergyProvider,
                        onTogglePlayPause = onTogglePlayPause,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Centered 3-Mode Precision Segmented Pill (黑胶 · 封面 · 磁带) — never floating awkwardly!
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.30f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("黑胶", "封面", "磁带").forEachIndexed { idx, label ->
                    val selected = stageVisualMode == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                            .applePressable(pressedScale = 0.92f) { stageVisualMode = idx }
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.56f),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.weight(0.36f))

        // Orderly Metadata Row: Title/Artist + Quality & Source badges left, Animated Like Heart right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        text = song.artistLine,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .applePressable(pressedScale = 0.97f, onClick = onNavigateArtist),
                    )
                    // Clickable Real Quality Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(0.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
                            .applePressable(pressedScale = 0.92f, onClick = onOpenQualitySheet)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = effectiveQualityLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                            color = Color.White.copy(alpha = 0.90f),
                            maxLines = 1,
                        )
                    }
                    playback.activeFallbackSource?.let { fb ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x2893E6C4))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "换源 · ${fb.badge}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF93E6C4),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            AnimatedLikeHeartButton(
                liked = isLiked,
                onToggle = onToggleLike,
            )
        }

        Spacer(Modifier.height(14.dp))

        playback.error?.let { failure ->
            Text(
                text = failure.kind.toFriendlyMessage(failure.detail),
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFFFB4A8),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 26.dp, vertical = 4.dp),
            )
        }

        BorderlessTransportDeck(
            playback = playback,
            positionMsFlow = positionMsFlow,
            compact = false,
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onSkipPrevious = onSkipPrevious,
            onSeekTo = onSeekTo,
            onSeekBy = onSeekBy,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onOpenQualitySheet = onOpenQualitySheet,
            onOpenAudioFxSheet = onOpenAudioFxSheet,
            onOpenCommentsSheet = onOpenCommentsSheet,
            onOpenMoreSheet = onOpenMoreSheet,
        )
    }
}

@Composable
private fun LandscapeVinylStudioStage(
    song: Song,
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    isLiked: Boolean,
    atmosphere: ArtworkAtmosphere,
    lyricsState: LyricsUiState,
    transcriptState: TranscriptUiState = TranscriptUiState(),
    lyricOffsetMs: Long,
    showTranslation: Boolean,
    showRomanization: Boolean,
    lyricFontScale: LyricFontScale,
    richMotion: Boolean,
    audioEnergyProvider: () -> Float,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit = {},
    onToggleLike: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onOpenAudioFxSheet: () -> Unit,
    onOpenCommentsSheet: () -> Unit,
    onOpenMoreSheet: () -> Unit,
    onToggleTranslation: () -> Unit,
    onToggleRomanization: () -> Unit,
    onCycleLyricAlign: () -> Unit,
    onCycleLyricFontScale: () -> Unit,
    onAdjustLyricOffset: (Long) -> Unit,
    onResetLyricOffset: () -> Unit,
    onOpenPoster: (Int) -> Unit,
    onRetryLyrics: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(0.54f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            LiquidVinylTurntableStage(
                song = song,
                atmosphere = atmosphere,
                isPlaying = playback.isPlaying,
                richMotion = richMotion,
                audioEnergyProvider = audioEnergyProvider,
                onTogglePlayPause = onTogglePlayPause,
                modifier = Modifier.fillMaxWidth(0.95f),
            )
        }

        Spacer(Modifier.width(16.dp))

        Column(
            modifier = Modifier
                .weight(0.46f)
                .fillMaxHeight(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    )
                    Text(
                        text = song.artistLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AnimatedLikeHeartButton(
                    liked = isLiked,
                    onToggle = onToggleLike,
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AppleLyricsView(
                    lyricsState = lyricsState,
                    positionMsFlow = positionMsFlow,
                    isPlaying = playback.isPlaying,
                    playbackSpeed = playback.speed,
                    lyricOffsetMs = lyricOffsetMs,
                    showTranslation = showTranslation,
                    showRomanization = showRomanization,
                    motionQuality = if (richMotion) MotionQuality.RICH else MotionQuality.BALANCED,
                    lyricAlign = LyricAlignMode.CENTER,
                    lyricFontScale = lyricFontScale,
                    onSeekTo = onSeekTo,
                    onToggleTranslation = onToggleTranslation,
                    onToggleRomanization = onToggleRomanization,
                    onCycleAlign = onCycleLyricAlign,
                    onCycleFontScale = onCycleLyricFontScale,
                    onAdjustOffset = onAdjustLyricOffset,
                    onResetOffset = onResetLyricOffset,
                    onOpenPoster = onOpenPoster,
                    onRetry = onRetryLyrics,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            BorderlessTransportDeck(
                playback = playback,
                positionMsFlow = positionMsFlow,
                compact = true,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
                onSeekTo = onSeekTo,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                onOpenQualitySheet = onOpenQualitySheet,
                onOpenAudioFxSheet = onOpenAudioFxSheet,
                onOpenCommentsSheet = onOpenCommentsSheet,
                onOpenMoreSheet = onOpenMoreSheet,
            )
        }
    }
}

/**
 * High-craft Animated Like Heart with spring bounce + expanding luminous crimson burst ring + haptic!
 */
@Composable
private fun AnimatedLikeHeartButton(
    liked: Boolean,
    onToggle: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val burstProgress = remember { Animatable(1f) }
    var lastLiked by remember { mutableStateOf(liked) }

    LaunchedEffect(liked) {
        if (liked && !lastLiked) {
            burstProgress.snapTo(0f)
            burstProgress.animateTo(1f, tween(420))
        }
        lastLiked = liked
    }

    val scale by animateFloatAsState(
        targetValue = if (liked) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 560f),
        label = "heartPop",
    )
    val tint by animateColorAsState(
        targetValue = if (liked) Color(0xFFFF375F) else Color.White.copy(alpha = 0.76f),
        animationSpec = tween(220),
        label = "heartTint",
    )

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .applePressable(pressedScale = 0.80f) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (burstProgress.value < 0.99f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = burstProgress.value
                val r = size.minDimension * (0.24f + p * 0.26f)
                drawCircle(
                    color = Color(0xFFFF375F).copy(alpha = (1f - p) * 0.65f),
                    radius = r,
                    style = Stroke(width = (1f - p) * 3.dp.toPx()),
                )
            }
        }
        Icon(
            imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "喜欢",
            tint = tint,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}

@Composable
private fun InlineActiveLyricPreview(
    lyricsState: LyricsUiState,
    positionMsFlow: StateFlow<Long>,
    lyricOffsetMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val posMs by positionMsFlow.collectAsStateWithLifecycle()
    val lines = lyricsState.data?.lines.orEmpty()
    val activeText = remember(lines, posMs, lyricOffsetMs) {
        if (lines.isEmpty()) return@remember null
        val t = (posMs + lyricOffsetMs + 80L).coerceAtLeast(0L)
        val idx = lines.indexOfLast { it.startMs <= t }
        lines.getOrNull(idx)?.text?.takeIf { it.isNotBlank() }
    }

    Box(
        modifier = modifier
            .height(24.dp)
            .applePressable(pressedScale = 0.98f, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        AnimatedContent(
            targetState = activeText ?: "轻触或左滑查看逐字歌词",
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "inlineLyric",
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = if (activeText != null) 0.74f else 0.36f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MinimalModeTabs(
    current: FullPlayerPageMode,
    isLongForm: Boolean = false,
    onSelect: (FullPlayerPageMode) -> Unit,
) {
    val items = listOf(
        FullPlayerPageMode.TURNTABLE to "唱片",
        FullPlayerPageMode.LYRICS to if (isLongForm) "章节" else "歌词",
        FullPlayerPageMode.QUEUE to "队列",
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (mode, label) ->
            val active = mode == current
            val indicatorW by animateDpAsState(
                targetValue = if (active) 18.dp else 0.dp,
                animationSpec = spring(dampingRatio = 0.76f, stiffness = 440f),
                label = "tabInd",
            )
            val textColor by animateColorAsState(
                targetValue = Color.White.copy(alpha = if (active) 0.98f else 0.44f),
                animationSpec = tween(200),
                label = "tabCol",
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .applePressable(pressedScale = 0.90f) { onSelect(mode) }
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                    ),
                    color = textColor,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(indicatorW)
                        .height(2.2.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.94f)),
                )
            }
        }
    }
}

@Composable
private fun BorderlessTransportDeck(
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    compact: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit = {},
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onOpenAudioFxSheet: () -> Unit,
    onOpenCommentsSheet: () -> Unit,
    onOpenMoreSheet: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val isLongForm = playback.song?.contentKind != null && playback.song?.contentKind != ContentKind.MUSIC
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val durationMs = playback.durationMs.coerceAtLeast(1L)
    val chapterFractions = remember(playback.song?.mid, playback.song?.showNotes, durationMs) {
        parseShowNoteChapters(playback.song?.showNotes.orEmpty())
            .mapNotNull { ch -> (ch.startMs.toFloat() / durationMs.toFloat()).takeIf { it in 0.01f..0.99f } }
    }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    val progress = if (scrubbing) scrubFraction else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val displayPos = if (scrubbing) (scrubFraction * durationMs).toLong() else positionMs

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 18.dp else 26.dp, vertical = if (compact) 6.dp else 10.dp),
    ) {
        OnduneWaveformLensSlider(
            value = progress,
            durationMs = playback.durationMs,
            isPlaying = playback.isPlaying,
            isBuffering = playback.isBuffering,
            chapterFractions = chapterFractions,
            activeColor = Color.White,
            inactiveColor = Color.White.copy(alpha = 0.22f),
            formatTime = ::formatDurationMs,
            onScrubPreview = { frac ->
                if (frac != null) {
                    scrubbing = true
                    scrubFraction = frac
                } else {
                    scrubbing = false
                }
            },
            onSeekCommit = { frac ->
                scrubbing = false
                onSeekTo((frac * durationMs).toLong())
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            OdometerText(
                text = formatDurationMs(displayPos),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.62f),
            )
            OdometerText(
                text = formatDurationMs(playback.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.56f),
            )
        }

        Spacer(Modifier.height(if (compact) 8.dp else 18.dp))

        // Clean 3-button focal transport row (Prev · Play/Pause · Next; or -15s · Play/Pause · +30s for long-form)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 28.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            if (isLongForm) {
                QuietIconAction(
                    icon = Icons.Rounded.Replay10,
                    contentDescription = "快退 15 秒",
                    tint = Color.White.copy(alpha = 0.92f),
                    iconSize = 32.dp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSeekBy(-15_000L)
                    },
                )
            } else {
                QuietIconAction(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "上一首",
                    tint = Color.White.copy(alpha = 0.94f),
                    iconSize = if (compact) 34.dp else 38.dp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipPrevious()
                    },
                )
            }

            // Focal Play/Pause circle with tactile curvature halo & VoiceMatrix buffering
            val playGlowAlpha by animateFloatAsState(
                targetValue = if (playback.isPlaying) 0.28f else 0.0f,
                animationSpec = tween(420),
                label = "playHalo",
            )
            Box(
                modifier = Modifier
                    .size(if (compact) 58.dp else 72.dp)
                    .shadow(
                        elevation = if (playback.isPlaying) 18.dp else 6.dp,
                        shape = CircleShape,
                        ambientColor = Color.White.copy(alpha = playGlowAlpha),
                        spotColor = Color.White.copy(alpha = playGlowAlpha),
                    )
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                    .applePressable(pressedScale = 0.86f) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlayPause()
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (playback.isBuffering) {
                    VoiceMatrixIndicator(
                        color = Color(0xFF14161B),
                        size = 24.dp,
                    )
                } else {
                    AnimatedContent(
                        targetState = playback.isPlaying,
                        transitionSpec = {
                            (scaleIn(initialScale = 0.72f, animationSpec = tween(160)) + fadeIn(tween(150))) togetherWith
                                (scaleOut(targetScale = 0.72f, animationSpec = tween(140)) + fadeOut(tween(130)))
                        },
                        label = "playPauseMorph",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "暂停" else "播放",
                            tint = Color(0xFF14161B),
                            modifier = Modifier.size(if (compact) 28.dp else 36.dp),
                        )
                    }
                }
            }

            if (isLongForm) {
                QuietIconAction(
                    icon = Icons.Rounded.Forward30,
                    contentDescription = "快进 30 秒",
                    tint = Color.White.copy(alpha = 0.92f),
                    iconSize = 32.dp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSeekBy(30_000L)
                    },
                )
            } else {
                QuietIconAction(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "下一首",
                    tint = Color.White.copy(alpha = 0.94f),
                    iconSize = if (compact) 34.dp else 38.dp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipNext()
                    },
                )
            }
        }

        if (!compact) {
            Spacer(Modifier.height(16.dp))
            // Minimal 4-icon quiet utility footer (PlayMode/Speed · DSP/Timer · Comments · More)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isLongForm) {
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .applePressable(pressedScale = 0.90f, onClick = onOpenAudioFxSheet)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${playback.speed}x",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White.copy(alpha = 0.84f),
                        )
                    }
                } else {
                    val modeIcon = when {
                        playback.shuffle -> Icons.Rounded.Shuffle
                        playback.repeatMode == RepeatMode.ONE -> Icons.Rounded.RepeatOne
                        else -> Icons.Rounded.Repeat
                    }
                    val modeActive = playback.shuffle || playback.repeatMode != RepeatMode.OFF
                    QuietIconAction(
                        icon = modeIcon,
                        contentDescription = "切换播放模式",
                        tint = if (modeActive) Color.White else Color.White.copy(alpha = 0.56f),
                        activeDot = modeActive,
                        iconSize = 21.dp,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            when {
                                playback.shuffle -> {
                                    onToggleShuffle()
                                    if (playback.repeatMode != RepeatMode.ONE) onCycleRepeat()
                                }
                                playback.repeatMode == RepeatMode.ONE -> onCycleRepeat()
                                else -> onToggleShuffle()
                            }
                        },
                    )
                }

                val fxActive = playback.equalizerPreset != null || playback.skipSilence || playback.sleepEndOfTrack
                QuietIconAction(
                    icon = Icons.Rounded.GraphicEq,
                    contentDescription = "音效与定时",
                    tint = if (fxActive) Color.White else Color.White.copy(alpha = 0.68f),
                    activeDot = fxActive,
                    iconSize = 21.dp,
                    onClick = onOpenAudioFxSheet,
                )

                if (isLongForm) {
                    QuietIconAction(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "下一集",
                        tint = Color.White.copy(alpha = 0.68f),
                        iconSize = 22.dp,
                        onClick = onSkipNext,
                    )
                } else {
                    QuietIconAction(
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = "评论",
                        tint = Color.White.copy(alpha = 0.68f),
                        iconSize = 20.dp,
                        onClick = onOpenCommentsSheet,
                    )
                }

                QuietIconAction(
                    icon = Icons.Rounded.MoreHoriz,
                    contentDescription = "更多",
                    tint = Color.White.copy(alpha = 0.68f),
                    iconSize = 22.dp,
                    onClick = onOpenMoreSheet,
                )
            }
        }
    }
}

@Composable
private fun QuietIconAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    iconSize: Dp,
    activeDot: Boolean = false,
    onClick: () -> Unit,
) {
    val animatedTint by animateColorAsState(tint, tween(180), label = "iconTint")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .applePressable(pressedScale = 0.82f, onClick = onClick),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = animatedTint,
            modifier = Modifier.size(iconSize),
        )
        if (activeDot) {
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerQueueView(
    playback: PlaybackState,
    onJumpToIndex: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    val queue = playback.queue
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "待播清单 · ${queue.size}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
            if (playback.queueIndex in queue.indices) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .applePressable(pressedScale = 0.92f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                listState.animateScrollToItem((playback.queueIndex - 2).coerceAtLeast(0))
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
                    Text("定位当前", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.90f))
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(queue, key = { idx, item -> "${idx}_${item.mid}" }) { idx, item ->
                val isCurrent = idx == playback.queueIndex
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value == SwipeToDismissBoxValue.EndToStart) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRemove(idx)
                            true
                        } else false
                    },
                )

                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    backgroundContent = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xCCEF4444))
                                .padding(end = 20.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "移除", tint = Color.White)
                        }
                    },
                    content = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isCurrent) Color.White.copy(alpha = 0.14f) else Color(0xFF1F222A).copy(alpha = 0.45f))
                                .applePressable(pressedScale = 0.98f) { onJumpToIndex(idx) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.size(42.dp)) {
                                OnduneArtwork(
                                    url = item.coverUrl,
                                    contentDescription = item.title,
                                    shape = RoundedCornerShape(9.dp),
                                    borderWidth = 0.dp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Color.Black.copy(alpha = 0.35f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AnimatedEqualizerBars(isPlaying = playback.isPlaying, color = Color.White)
                                    }
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = Color.White.copy(alpha = if (isCurrent) 1f else 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = item.artistLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.55f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                )
            }
        }
    }
}

private val showNoteChapterRegex = Regex("""(?m)^\s*[\[【(]?(\d{1,2}:\d{2}(?::\d{2})?)[\]】)]?\s*[-—:：\s]*([^\r\n]{2,90})$""")

private fun parseShowNoteChapters(notes: String): List<ChapterMarker> {
    if (notes.isBlank()) return emptyList()
    return showNoteChapterRegex.findAll(notes).mapNotNull { m ->
        val parts = m.groupValues[1].split(':').mapNotNull { it.toLongOrNull() }
        val ms = when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            else -> return@mapNotNull null
        }
        val title = m.groupValues[2].trim()
        if (title.isBlank()) null else ChapterMarker(title = title, startMs = ms)
    }.distinctBy { it.startMs }.sortedBy { it.startMs }.toList()
}

@Composable
private fun ShowNotesAndChaptersView(
    song: Song,
    transcriptState: TranscriptUiState,
    positionMsFlow: StateFlow<Long>,
    onSeekTo: (Long) -> Unit,
) {
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val chapters = remember(song.mid, song.showNotes) { parseShowNoteChapters(song.showNotes) }
    val segments = transcriptState.segments
    var fontScaleIdx by remember { mutableIntStateOf(1) } // 0=14sp, 1=16sp, 2=19sp
    val fontSizes = listOf(14.sp, 16.sp, 19.sp)
    val lineHeights = listOf(22.sp, 26.sp, 30.sp)

    if (transcriptState.loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                Text("正在加载 AI 同步文稿…", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
            }
        }
        return
    }

    if (segments.isNotEmpty()) {
        val listState = rememberLazyListState()
        val activeIndex = remember(positionMs, segments) {
            segments.indexOfLast { positionMs >= it.startMs }.coerceAtLeast(0)
        }
        LaunchedEffect(activeIndex) {
            runCatching { listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0)) }
        }
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "AI 原文同步阅读 · 点击任意段落跳转",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.68f),
                )
                LiquidGlassButton(
                    onClick = { fontScaleIdx = (fontScaleIdx + 1) % fontSizes.size },
                    height = 30.dp,
                    darkGlass = true,
                ) {
                    Text(
                        text = when (fontScaleIdx) {
                            0 -> "字号 · 小"
                            2 -> "字号 · 大"
                            else -> "字号 · 中"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(segments, key = { idx, seg -> "${seg.startMs}_$idx" }) { idx, seg ->
                    val active = idx == activeIndex
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = if (active) 0.14f else 0.03f))
                            .applePressable(pressedScale = 0.98f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSeekTo(seg.startMs)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = formatDurationMs(seg.startMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) Color(0xFFF97316) else Color.White.copy(alpha = 0.42f),
                            )
                            Text(
                                text = seg.text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = fontSizes[fontScaleIdx],
                                    lineHeight = lineHeights[fontScaleIdx],
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = Color.White.copy(alpha = if (active) 0.98f else 0.66f),
                            )
                        }
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (chapters.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "时间轴章节 · ${chapters.size} 节",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.92f),
                )
                chapters.forEachIndexed { idx, ch ->
                    val nextStart = chapters.getOrNull(idx + 1)?.startMs ?: Long.MAX_VALUE
                    val active = positionMs in ch.startMs until nextStart
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = if (active) 0.16f else 0.07f))
                            .applePressable(pressedScale = 0.97f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSeekTo(ch.startMs)
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = formatDurationMs(ch.startMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (active) Color(0xFFA78BFA) else Color.White.copy(alpha = 0.62f),
                        )
                        Text(
                            text = ch.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            ),
                            color = Color.White.copy(alpha = if (active) 0.98f else 0.80f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "节目简介 (Show Notes)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White.copy(alpha = 0.92f),
            )
            Text(
                text = song.showNotes.ifBlank { "本集暂无 AI 文稿或节目简介，可在下方音效/定时面板开启跳过静音、3.0x 倍速或按集定时停止。" },
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                color = Color.White.copy(alpha = 0.78f),
            )
        }
    }
}


/**
 * Apple Music–inspired physical floating album cover stage (Dual-Mode counterpart to LiquidVinylTurntableStage):
 * - Physical Play-Lift (1.0f + rich colored ambient elevation) vs Pause-Sink (0.86f + compact shadow)
 * - Audio-reactive soft aura ring pulsing gently with real DSP energy
 * - Crisp top specular bevel highlight simulating physical acrylic sleeve glass
 */
@Composable
private fun AppleFloatingCoverStage(
    song: Song,
    atmosphere: ArtworkAtmosphere,
    isPlaying: Boolean,
    audioEnergyFlow: StateFlow<Float>,
    audioReactiveMultiplier: Float,
    onTogglePlayPause: () -> Unit,
) {
    val coverScaleState = animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.86f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 320f),
        label = "appleCoverPlayLift",
    )
    val elevDp by animateDpAsState(
        targetValue = if (isPlaying) 34.dp else 10.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 300f),
        label = "appleCoverElev",
    )
    val energyState = audioEnergyFlow.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Audio-reactive soft colored ambient back-halo (read in graphicsLayer: 0 recompositions!)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .aspectRatio(1f)
                .graphicsLayer {
                    val e = if (isPlaying) (energyState.value * audioReactiveMultiplier).coerceIn(0f, 1f) else 0f
                    val s = coverScaleState.value * (1.03f + e * 0.06f)
                    scaleX = s
                    scaleY = s
                    alpha = if (isPlaying) 0.55f + e * 0.25f else 0.18f
                }
                .background(
                    Brush.radialGradient(
                        listOf(
                            atmosphere.accent.copy(alpha = 0.65f),
                            atmosphere.primary.copy(alpha = 0.22f),
                            Color.Transparent,
                        )
                    ),
                    CircleShape,
                ),
        )

        // Floating physical album cover sleeve with specular glass rim
        Box(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .aspectRatio(1f)
                .graphicsLayer {
                    val e = if (isPlaying) (energyState.value * audioReactiveMultiplier).coerceIn(0f, 1f) else 0f
                    val s = coverScaleState.value * (1f + e * 0.025f)
                    scaleX = s
                    scaleY = s
                }
                .shadow(
                    elevation = elevDp,
                    shape = shape,
                    ambientColor = atmosphere.accent.copy(alpha = 0.55f),
                    spotColor = atmosphere.primary.copy(alpha = 0.65f),
                )
                .clip(shape)
                .applePressable(pressedScale = 0.96f, onClick = onTogglePlayPause),
        ) {
            OnduneArtwork(
                url = song.coverUrl,
                contentDescription = song.title,
                shape = shape,
                borderWidth = 0.dp,
                modifier = Modifier.fillMaxSize(),
            )
            // Specular acrylic top-left sheen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.12f),
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.55f),
                                Color.White.copy(alpha = 0.10f),
                                Color.White.copy(alpha = 0.24f),
                            )
                        ),
                        shape = shape,
                    ),
            )
        }
    }
}
