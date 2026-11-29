package app.ondune.music.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.core.model.RepeatMode
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.AnimatedEqualizerBars
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.graphics.CoverArtworkPreviewDialog
import app.ondune.music.ui.graphics.FluidAuroraBackground
import app.ondune.music.ui.graphics.LiquidGlassCircleButton
import app.ondune.music.ui.graphics.LiquidGlassSurface
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.OnduneWaveformSlider
import app.ondune.music.ui.state.LyricsUiState
import app.ondune.music.ui.theme.MotionQuality
import app.ondune.music.ui.theme.OnduneSprings
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import app.ondune.music.ui.theme.formatDurationMs
import app.ondune.music.ui.theme.shortLabel
import app.ondune.music.ui.theme.toFriendlyMessage
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class FullPlayerPageMode { ARTWORK, LYRICS, QUEUE }

@Composable
fun FullPlayerOverlay(
    visible: Boolean,
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    isLiked: Boolean,
    atmosphere: ArtworkAtmosphere,
    motionQuality: MotionQuality,
    lyricsState: LyricsUiState,
    lyricOffsetMs: Long,
    showTranslation: Boolean,
    showRomanization: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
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
    onAdjustLyricOffset: (Long) -> Unit,
    onResetLyricOffset: () -> Unit,
    onRetryLyrics: () -> Unit,
    onDragProgressChanged: (Float) -> Unit = {},
) {
    AnimatedVisibility(
        visible = visible && playback.song != null,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f),
        ) + fadeIn(tween(200)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = spring(dampingRatio = 0.94f, stiffness = 420f),
        ) + fadeOut(tween(180)),
    ) {
        val song = playback.song ?: return@AnimatedVisibility
        var mode by remember { mutableStateOf(FullPlayerPageMode.ARTWORK) }
        var vinylMode by remember { mutableStateOf(false) }
        var showCoverPreview by remember { mutableStateOf(false) }

        val playerHazeState = remember { HazeState() }
        val dragOffsetY = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()

        LaunchedEffect(dragOffsetY.value) {
            onDragProgressChanged((dragOffsetY.value / 720f).coerceIn(0f, 1f))
        }

        BackHandler(enabled = true) {
            if (mode != FullPlayerPageMode.ARTWORK) {
                mode = FullPlayerPageMode.ARTWORK
            } else {
                onDismiss()
            }
        }

        val cornerRadius = ((dragOffsetY.value / 160f).coerceIn(0f, 1f) * 38f).dp
        val dismissScale = 1f - ((dragOffsetY.value / 1800f).coerceIn(0f, 0.08f))

        val verticalDismissModifier = Modifier.pointerInput(Unit) {
            detectVerticalDragGestures(
                onDragEnd = {
                    scope.launch {
                        if (dragOffsetY.value > 155f) {
                            onDismiss()
                            dragOffsetY.snapTo(0f)
                            onDragProgressChanged(0f)
                        } else {
                            dragOffsetY.animateTo(0f, OnduneSprings.SheetExpand)
                        }
                    }
                },
                onDragCancel = {
                    scope.launch { dragOffsetY.animateTo(0f, OnduneSprings.SheetExpand) }
                },
                onVerticalDrag = { _, delta ->
                    scope.launch {
                        dragOffsetY.snapTo((dragOffsetY.value + delta).coerceAtLeast(0f))
                    }
                },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                .graphicsLayer {
                    scaleX = dismissScale
                    scaleY = dismissScale
                }
                .clip(RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius))
        ) {
            // Dual-Layer Living Backdrop registered as Haze Source for true Liquid Glass controls
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = playerHazeState)
            ) {
                FluidAuroraBackground(
                    atmosphere = atmosphere,
                    isPlaying = playback.isPlaying,
                    motionQuality = motionQuality,
                    modifier = Modifier.fillMaxSize(),
                )
                if (!song.coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(song.coverUrl)
                            .crossfade(700)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(76.dp)
                            .graphicsLayer { alpha = 0.24f },
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.20f),
                                0.48f to Color.Black.copy(alpha = 0.14f),
                                1.0f to Color.Black.copy(alpha = 0.44f),
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Flagship Top Bar: Liquid Glass Dismiss · Liquid Glass Mode Switcher · Vinyl Mode Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(verticalDismissModifier)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LiquidGlassCircleButton(
                        onClick = onDismiss,
                        size = 38.dp,
                        hazeState = playerHazeState,
                        darkGlass = true,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "收起播放器",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    PlayerModePillSwitcher(
                        mode = mode,
                        hazeState = playerHazeState,
                        onSelectMode = { mode = it },
                    )

                    LiquidGlassCircleButton(
                        onClick = {
                            if (mode == FullPlayerPageMode.ARTWORK) {
                                vinylMode = !vinylMode
                            } else {
                                onOpenMoreSheet(song)
                            }
                        },
                        size = 38.dp,
                        hazeState = playerHazeState,
                        darkGlass = true,
                    ) {
                        Icon(
                            imageVector = if (mode == FullPlayerPageMode.ARTWORK) Icons.Rounded.Album else Icons.Rounded.MoreHoriz,
                            contentDescription = if (mode == FullPlayerPageMode.ARTWORK) "切换黑胶唱片/封面" else "更多",
                            tint = if (vinylMode && mode == FullPlayerPageMode.ARTWORK) atmosphere.accent else Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Upper Stage: Artwork Showcase / 120fps Synced Lyrics / Queue
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240))) togetherWith
                            (fadeOut(tween(170)) + scaleOut(targetScale = 0.98f, animationSpec = tween(170)))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .then(if (mode == FullPlayerPageMode.ARTWORK) verticalDismissModifier else Modifier),
                    label = "fullPlayerStage",
                ) { currentMode ->
                    when (currentMode) {
                        FullPlayerPageMode.ARTWORK -> {
                            ArtworkPagerHeroStage(
                                song = song,
                                queue = playback.queue.ifEmpty { listOf(song) },
                                queueIndex = playback.queueIndex.coerceAtLeast(0),
                                isPlaying = playback.isPlaying,
                                isLiked = isLiked,
                                vinylMode = vinylMode,
                                qualityLabel = playback.quality.shortLabel,
                                atmosphere = atmosphere,
                                hazeState = playerHazeState,
                                lyricsState = lyricsState,
                                positionMsFlow = positionMsFlow,
                                lyricOffsetMs = lyricOffsetMs,
                                onToggleLike = onToggleLike,
                                onOpenMore = { onOpenMoreSheet(song) },
                                onOpenQuality = onOpenQualitySheet,
                                onOpenLyrics = { mode = FullPlayerPageMode.LYRICS },
                                onOpenCoverPreview = { showCoverPreview = true },
                                onSelectQueueIndex = onJumpToQueueIndex,
                                onNavigateArtist = {
                                    song.artists.firstOrNull()?.mid?.let { mid ->
                                        onDismiss()
                                        onNavigateArtist(mid)
                                    }
                                },
                            )
                        }

                        FullPlayerPageMode.LYRICS -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                MusicOneLyricsHeader(
                                    song = song,
                                    isLiked = isLiked,
                                    hazeState = playerHazeState,
                                    onCoverClick = { mode = FullPlayerPageMode.ARTWORK },
                                    onToggleLike = onToggleLike,
                                )
                                AppleLyricsView(
                                    lyricsState = lyricsState,
                                    positionMsFlow = positionMsFlow,
                                    isPlaying = playback.isPlaying,
                                    playbackSpeed = playback.speed,
                                    lyricOffsetMs = lyricOffsetMs,
                                    showTranslation = showTranslation,
                                    showRomanization = showRomanization,
                                    motionQuality = motionQuality,
                                    onSeekTo = onSeekTo,
                                    onToggleTranslation = onToggleTranslation,
                                    onToggleRomanization = onToggleRomanization,
                                    onAdjustOffset = onAdjustLyricOffset,
                                    onResetOffset = onResetLyricOffset,
                                    onRetry = onRetryLyrics,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        FullPlayerPageMode.QUEUE -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                MusicOneLyricsHeader(
                                    song = song,
                                    isLiked = isLiked,
                                    hazeState = playerHazeState,
                                    onCoverClick = { mode = FullPlayerPageMode.ARTWORK },
                                    onToggleLike = onToggleLike,
                                )
                                PlayerQueueView(
                                    playback = playback,
                                    hazeState = playerHazeState,
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeat = onCycleRepeat,
                                    onJumpToIndex = onJumpToQueueIndex,
                                    onMoveItem = onMoveQueueItem,
                                    onRemoveItem = onRemoveQueueItem,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Isolated Waveform Progress + Liquid Glass Transport Controls
                if (mode != FullPlayerPageMode.QUEUE) {
                    PlayerWaveformAndTransportDeck(
                        playback = playback,
                        positionMsFlow = positionMsFlow,
                        hazeState = playerHazeState,
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onCycleRepeat = onCycleRepeat,
                    )
                }

                // Liquid Glass Bottom Action Capsule
                FullPlayerBottomDock(
                    activeMode = mode,
                    hasSleepTimer = playback.sleepRemainingMs != null,
                    speed = playback.speed,
                    hazeState = playerHazeState,
                    onToggleLyrics = {
                        mode = if (mode == FullPlayerPageMode.LYRICS) FullPlayerPageMode.ARTWORK else FullPlayerPageMode.LYRICS
                    },
                    onOpenAudioFx = onOpenAudioFxSheet,
                    onOpenComments = onOpenCommentsSheet,
                    onToggleQueue = {
                        mode = if (mode == FullPlayerPageMode.QUEUE) FullPlayerPageMode.ARTWORK else FullPlayerPageMode.QUEUE
                    },
                )
            }
        }

        if (showCoverPreview) {
            CoverArtworkPreviewDialog(
                coverUrl = song.coverUrl,
                title = song.title,
                onDismiss = { showCoverPreview = false },
            )
        }
    }
}

@Composable
private fun PlayerWaveformAndTransportDeck(
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    hazeState: HazeState,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    // Only this tiny leaf composable collects positionMsFlow!
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    var scrubPreviewFraction by remember { mutableStateOf<Float?>(null) }

    val safeDuration = playback.durationMs.coerceAtLeast(1L)
    val liveFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayFraction = scrubPreviewFraction ?: liveFraction
    val displayPosMs = (displayFraction * safeDuration).toLong()
    val remainMs = (safeDuration - displayPosMs).coerceAtLeast(0L)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
    ) {
        // Floating Liquid Glass Time Tooltip while scrubbing
        AnimatedVisibility(
            visible = scrubPreviewFraction != null,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.85f),
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(14.dp),
                hazeState = hazeState,
                darkGlass = true,
                modifier = Modifier.padding(bottom = 2.dp),
            ) {
                Text(
                    text = "${formatDurationMs(displayPosMs)} / ${formatDurationMs(safeDuration)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        OnduneWaveformSlider(
            value = liveFraction,
            isPlaying = playback.isPlaying,
            isBuffering = playback.isBuffering,
            onSeekCommit = { frac -> onSeekTo((frac * safeDuration).toLong()) },
            onScrubPreview = { scrubPreviewFraction = it },
            activeColor = Color.White,
            inactiveColor = Color.White.copy(alpha = 0.24f),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDurationMs(displayPosMs),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = if (scrubPreviewFraction != null) 0.96f else 0.64f),
            )
            Text(
                text = "-${formatDurationMs(remainMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = if (scrubPreviewFraction != null) 0.96f else 0.64f),
            )
        }

        playback.error?.let { err ->
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x55FF375F))
                    .border(0.6.dp, Color(0x88FF6B8A), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = err.kind.toFriendlyMessage(err.detail),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 5-Button Transport Row centered around a 68dp Luminous Liquid Glass Play Orb
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .applePressable(pressedScale = 0.84f, onClick = onToggleShuffle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "随机播放",
                    tint = if (playback.shuffle) Color.White else Color.White.copy(alpha = 0.46f),
                    modifier = Modifier.size(22.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .applePressable(pressedScale = 0.80f, onClick = onSkipPrevious),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一首", tint = Color.White, modifier = Modifier.size(38.dp))
            }

            // Luminous Liquid Glass Play/Pause Orb
            LiquidGlassSurface(
                shape = CircleShape,
                hazeState = hazeState,
                darkGlass = true,
                borderWidth = 1.2.dp,
                modifier = Modifier
                    .size(68.dp)
                    .applePressable(pressedScale = 0.86f, onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                if (playback.isBuffering) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.6.dp,
                        modifier = Modifier.size(26.dp),
                    )
                } else {
                    AnimatedContent(
                        targetState = playback.isPlaying,
                        transitionSpec = {
                            (fadeIn(tween(140)) + scaleIn(initialScale = 0.7f)) togetherWith
                                (fadeOut(tween(110)) + scaleOut(targetScale = 0.7f))
                        },
                        label = "fullPlayOrbIcon",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "暂停" else "播放",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .applePressable(pressedScale = 0.80f, onClick = onSkipNext),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = Color.White, modifier = Modifier.size(38.dp))
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .applePressable(pressedScale = 0.84f, onClick = onCycleRepeat),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (playback.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "循环模式",
                    tint = if (playback.repeatMode == RepeatMode.OFF) Color.White.copy(alpha = 0.46f) else Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun ArtworkPagerHeroStage(
    song: Song,
    queue: List<Song>,
    queueIndex: Int,
    isPlaying: Boolean,
    isLiked: Boolean,
    vinylMode: Boolean,
    qualityLabel: String,
    atmosphere: ArtworkAtmosphere,
    hazeState: HazeState,
    lyricsState: LyricsUiState,
    positionMsFlow: StateFlow<Long>,
    lyricOffsetMs: Long,
    onToggleLike: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenCoverPreview: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onNavigateArtist: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val safeIndex = queueIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeIndex) { queue.size.coerceAtLeast(1) }

    LaunchedEffect(safeIndex, queue.size) {
        if (safeIndex != pagerState.currentPage && safeIndex in 0 until pagerState.pageCount) {
            runCatching { pagerState.animateScrollToPage(safeIndex) }
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                if (settled != safeIndex && settled in queue.indices) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectQueueIndex(settled)
                }
            }
    }

    val coverScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.86f,
        animationSpec = OnduneSprings.CoverLift,
        label = "coverLift",
    )
    val coverShadow by animateDpAsState(
        targetValue = if (isPlaying) 28.dp else 10.dp,
        label = "coverShadow",
    )
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.18f else 1.0f,
        animationSpec = OnduneSprings.Bouncy,
        label = "heartBounce",
    )
    val haloTransition = rememberInfiniteTransition(label = "coverHalo")
    val haloPulse by haloTransition.animateFloat(
        initialValue = 0.24f,
        targetValue = 0.54f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = FastOutSlowInEasing),
            repeatMode = AnimRepeatMode.Reverse,
        ),
        label = "haloAlpha",
    )

    // Smooth continuous vinyl rotation when vinylMode && isPlaying
    val lifecycleOwner = LocalLifecycleOwner.current
    var vinylDegrees by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lifecycleOwner, vinylMode, isPlaying) {
        if (!vinylMode || !isPlaying) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNs = 0L
            while (isActive) {
                val now = withFrameNanos { it }
                if (lastNs != 0L) {
                    val dt = ((now - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
                    vinylDegrees = (vinylDegrees + dt * 20f) % 360f
                }
                lastNs = now
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 36.dp),
            pageSpacing = 20.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { page ->
            val pageSong = queue.getOrNull(page) ?: song
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
            val absOff = abs(pageOffset)
            val depthScale = (1f - absOff * 0.14f) * (if (page == pagerState.currentPage) coverScale else 0.88f)
            val depthAlpha = 1f - absOff * 0.44f

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                if (page == pagerState.currentPage && isPlaying) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = 1.12f
                                scaleY = 1.12f
                                alpha = haloPulse * (1f - absOff)
                            }
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        atmosphere.accent.copy(alpha = 0.72f),
                                        atmosphere.primary.copy(alpha = 0.34f),
                                        Color.Transparent,
                                    )
                                ),
                                shape = CircleShape,
                            )
                    )
                }

                AnimatedContent(
                    targetState = vinylMode,
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(initialScale = 0.88f)) togetherWith
                            (fadeOut(tween(180)) + scaleOut(targetScale = 0.92f))
                    },
                    label = "coverOrVinyl",
                ) { isVinyl ->
                    if (isVinyl) {
                        // Salt Player–inspired Translucent Vinyl Disc Stage
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.96f)
                                .aspectRatio(1f)
                                .graphicsLayer {
                                    scaleX = depthScale
                                    scaleY = depthScale
                                    alpha = depthAlpha
                                    rotationZ = if (page == pagerState.currentPage) vinylDegrees else 0f
                                }
                                .pointerInput(pageSong.mid) {
                                    detectTapGestures(
                                        onTap = { onOpenLyrics() },
                                        onLongPress = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onOpenCoverPreview()
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                val r = size.minDimension / 2f
                                drawCircle(
                                    brush = Brush.sweepGradient(
                                        listOf(
                                            Color(0xFF14161D),
                                            Color(0xFF2B2F3D),
                                            Color(0xFF101218),
                                            Color(0xFF33384A),
                                            Color(0xFF14161D),
                                        )
                                    ),
                                    radius = r,
                                )
                                // Fine specular vinyl grooves
                                listOf(0.92f, 0.84f, 0.76f, 0.68f).forEach { frac ->
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.09f),
                                        radius = r * frac,
                                        style = Stroke(width = 1.dp.toPx()),
                                    )
                                }
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.34f),
                                    radius = r - 1.dp.toPx(),
                                    style = Stroke(width = 1.4.dp.toPx()),
                                )
                            }
                            OnduneArtwork(
                                url = pageSong.coverUrl,
                                contentDescription = pageSong.title,
                                shape = CircleShape,
                                borderWidth = 2.dp,
                                borderColor = Color.White.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(0.64f).aspectRatio(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0E1016))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                            )
                        }
                    } else {
                        // Flagship Floating Album Cover with Diagonal Specular Glass Rim
                        OnduneArtwork(
                            url = pageSong.coverUrl,
                            contentDescription = pageSong.title,
                            shape = RoundedCornerShape(26.dp),
                            borderWidth = 1.1.dp,
                            borderColor = Color.White.copy(alpha = 0.34f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .graphicsLayer {
                                    scaleX = depthScale
                                    scaleY = depthScale
                                    alpha = depthAlpha
                                    rotationY = pageOffset * -12f
                                    cameraDistance = 14f * density
                                }
                                .shadow(
                                    elevation = if (page == pagerState.currentPage) coverShadow else 8.dp,
                                    shape = RoundedCornerShape(26.dp),
                                    ambientColor = atmosphere.accent.copy(alpha = 0.75f),
                                    spotColor = Color.Black.copy(alpha = 0.75f),
                                )
                                .pointerInput(pageSong.mid) {
                                    detectTapGestures(
                                        onTap = { onOpenLyrics() },
                                        onLongPress = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onOpenCoverPreview()
                                        },
                                    )
                                },
                        )
                    }
                }
            }
        }

        // Song Info + Quality Pill + Liquid Glass Heart & More
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp, fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = song.artistLine,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.74f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .applePressable(pressedScale = 0.98f, onClick = onNavigateArtist),
                    )
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(8.dp),
                        hazeState = hazeState,
                        darkGlass = true,
                        borderWidth = 0.7.dp,
                        modifier = Modifier.applePressable(pressedScale = 0.90f, onClick = onOpenQuality),
                    ) {
                        Text(
                            text = qualityLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            LiquidGlassCircleButton(
                onClick = onToggleLike,
                size = 40.dp,
                hazeState = hazeState,
                darkGlass = true,
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "取消喜欢" else "喜欢",
                    tint = if (isLiked) Color(0xFFFF4D6D) else Color.White,
                    modifier = Modifier
                        .size(21.dp)
                        .graphicsLayer {
                            scaleX = heartScale
                            scaleY = heartScale
                        },
                )
            }
            Spacer(Modifier.width(8.dp))
            LiquidGlassCircleButton(
                onClick = onOpenMore,
                size = 40.dp,
                hazeState = hazeState,
                darkGlass = true,
            ) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = "更多", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        Spacer(Modifier.height(10.dp))

        // Live Single-Line Synced Lyric Preview Capsule (tap -> full lyrics!)
        LiveLyricPreviewCapsule(
            lyricsState = lyricsState,
            positionMsFlow = positionMsFlow,
            lyricOffsetMs = lyricOffsetMs,
            hazeState = hazeState,
            onClick = onOpenLyrics,
        )

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LiveLyricPreviewCapsule(
    lyricsState: LyricsUiState,
    positionMsFlow: StateFlow<Long>,
    lyricOffsetMs: Long,
    hazeState: HazeState,
    onClick: () -> Unit,
) {
    val lines = lyricsState.data?.lines.orEmpty()
    val posMs by positionMsFlow.collectAsStateWithLifecycle()
    val currentText = remember(lines, posMs, lyricOffsetMs) {
        if (lines.isEmpty()) null
        else {
            val eff = (posMs + 60L - lyricOffsetMs).coerceAtLeast(0L)
            lines.lastOrNull { it.startMs <= eff }?.text ?: lines.firstOrNull()?.text
        }
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(16.dp),
        hazeState = hazeState,
        darkGlass = true,
        borderWidth = 0.7.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(36.dp)
            .applePressable(pressedScale = 0.98f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = currentText ?: if (lyricsState.loading) "正在同步歌词…" else "轻点查看逐字歌词",
            transitionSpec = {
                (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 }) togetherWith
                    (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 })
            },
            label = "liveLyricPill",
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
        }
    }
}

@Composable
private fun MusicOneLyricsHeader(
    song: Song,
    isLiked: Boolean,
    hazeState: HazeState,
    onCoverClick: () -> Unit,
    onToggleLike: () -> Unit,
) {
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.15f else 1.0f,
        animationSpec = OnduneSprings.Bouncy,
        label = "lyricHeaderHeart",
    )
    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        hazeState = hazeState,
        darkGlass = true,
        borderWidth = 0.8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OnduneArtwork(
                url = song.coverUrl,
                contentDescription = song.title,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .size(48.dp)
                    .applePressable(pressedScale = 0.92f, onClick = onCoverClick),
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .applePressable(pressedScale = 0.98f, onClick = onCoverClick),
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = song.artistLine,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .applePressable(pressedScale = 0.84f, onClick = onToggleLike),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "取消喜欢" else "喜欢",
                    tint = if (isLiked) Color(0xFFFF5A79) else Color.White.copy(alpha = 0.84f),
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer {
                            scaleX = heartScale
                            scaleY = heartScale
                        },
                )
            }
        }
    }
}

@Composable
private fun PlayerQueueView(
    playback: PlaybackState,
    hazeState: HazeState,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onJumpToIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QueueModePill(
                icon = Icons.Rounded.Shuffle,
                label = if (playback.shuffle) "随机已开" else "随机播放",
                active = playback.shuffle,
                hazeState = hazeState,
                onClick = onToggleShuffle,
                modifier = Modifier.weight(1f),
            )
            val repeatLabel = when (playback.repeatMode) {
                RepeatMode.OFF -> "顺序播放"
                RepeatMode.ALL -> "列表循环"
                RepeatMode.ONE -> "单曲循环"
            }
            QueueModePill(
                icon = if (playback.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                label = repeatLabel,
                active = playback.repeatMode != RepeatMode.OFF,
                hazeState = hazeState,
                onClick = onCycleRepeat,
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = "待播队列 · ${playback.queue.size} 首",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.68f),
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp),
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(playback.queue, key = { idx, item -> "${item.mid}_$idx" }) { index, item ->
                val isCurrent = index == playback.queueIndex
                LiquidGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    hazeState = hazeState,
                    darkGlass = true,
                    accentTint = if (isCurrent) Color.White else null,
                    borderWidth = if (isCurrent) 1.dp else 0.6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .applePressable(pressedScale = 0.98f, onClick = { onJumpToIndex(index) }),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.size(44.dp)) {
                            OnduneArtwork(
                                url = item.coverUrl,
                                contentDescription = item.title,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.45f)),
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
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.artistLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.68f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (index > 0) {
                            Box(
                                modifier = Modifier.size(30.dp).clip(CircleShape).applePressable { onMoveItem(index, index - 1) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "上移", tint = Color.White.copy(alpha = 0.76f), modifier = Modifier.size(16.dp))
                            }
                        }
                        if (index < playback.queue.lastIndex) {
                            Box(
                                modifier = Modifier.size(30.dp).clip(CircleShape).applePressable { onMoveItem(index, index + 1) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "下移", tint = Color.White.copy(alpha = 0.76f), modifier = Modifier.size(16.dp))
                            }
                        }
                        if (!isCurrent || playback.queue.size > 1) {
                            Box(
                                modifier = Modifier.size(30.dp).clip(CircleShape).applePressable { onRemoveItem(index) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "移除", tint = Color.White.copy(alpha = 0.70f), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueModePill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    hazeState: HazeState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(16.dp),
        hazeState = hazeState,
        darkGlass = true,
        accentTint = if (active) Color.White else null,
        modifier = modifier.applePressable(pressedScale = 0.95f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}

@Composable
private fun PlayerModePillSwitcher(
    mode: FullPlayerPageMode,
    hazeState: HazeState,
    onSelectMode: (FullPlayerPageMode) -> Unit,
) {
    val entries = listOf(
        FullPlayerPageMode.ARTWORK to "封面",
        FullPlayerPageMode.LYRICS to "歌词",
        FullPlayerPageMode.QUEUE to "队列",
    )
    val selectedIndex = entries.indexOfFirst { it.first == mode }.coerceAtLeast(0)
    val segWidth = 58.dp
    val indicatorX by animateDpAsState(
        targetValue = segWidth * selectedIndex,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 500f),
        label = "modePillX",
    )

    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        hazeState = hazeState,
        darkGlass = true,
        borderWidth = 0.9.dp,
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(modifier = Modifier.padding(3.dp), contentAlignment = Alignment.CenterStart) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorX)
                    .width(segWidth)
                    .height(30.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.26f))
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                entries.forEach { (itemMode, label) ->
                    val active = itemMode == mode
                    Box(
                        modifier = Modifier
                            .width(segWidth)
                            .height(30.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .applePressable(pressedScale = 0.92f) { onSelectMode(itemMode) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (active) Color.White else Color.White.copy(alpha = 0.70f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullPlayerBottomDock(
    activeMode: FullPlayerPageMode,
    hasSleepTimer: Boolean,
    speed: Float,
    hazeState: HazeState,
    onToggleLyrics: () -> Unit,
    onOpenAudioFx: () -> Unit,
    onOpenComments: () -> Unit,
    onToggleQueue: () -> Unit,
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        hazeState = hazeState,
        darkGlass = true,
        borderWidth = 0.9.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockIconButton(
                icon = Icons.Rounded.FormatQuote,
                contentDescription = "歌词",
                active = activeMode == FullPlayerPageMode.LYRICS,
                onClick = onToggleLyrics,
            )
            DockIconButton(
                icon = if (hasSleepTimer) Icons.Rounded.Timer else Icons.Rounded.GraphicEq,
                contentDescription = "音效与定时",
                active = hasSleepTimer || speed != 1f,
                onClick = onOpenAudioFx,
            )
            DockIconButton(
                icon = Icons.AutoMirrored.Rounded.Chat,
                contentDescription = "评论",
                active = false,
                onClick = onOpenComments,
            )
            DockIconButton(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = "待播队列",
                active = activeMode == FullPlayerPageMode.QUEUE,
                onClick = onToggleQueue,
            )
        }
    }
}

@Composable
private fun DockIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) Color.White.copy(alpha = 0.24f) else Color.Transparent)
            .applePressable(pressedScale = 0.86f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color.White else Color.White.copy(alpha = 0.74f),
            modifier = Modifier.size(23.dp),
        )
    }
}
