package app.ondune.music.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.core.model.RepeatMode
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.AnimatedEqualizerBars
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.graphics.CoverArtworkPreviewDialog
import app.ondune.music.ui.graphics.FluidAuroraBackground
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.OnduneWaveformSlider
import app.ondune.music.ui.graphics.exponentialRubberBand
import app.ondune.music.ui.state.LyricsUiState
import app.ondune.music.ui.theme.MotionQuality
import app.ondune.music.ui.theme.OnduneSprings
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import app.ondune.music.ui.theme.formatDurationMs
import app.ondune.music.ui.theme.shortLabel
import app.ondune.music.ui.theme.toFriendlyMessage
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class FullPlayerPageMode { ARTWORK, LYRICS, QUEUE }

@Composable
fun FullPlayerOverlay(
    visible: Boolean,
    playback: PlaybackState,
    positionMs: Long,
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
) {
    AnimatedVisibility(
        visible = visible && playback.song != null,
        enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(360)) + fadeIn(tween(220)),
        exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(290)) + fadeOut(tween(180)),
    ) {
        val song = playback.song ?: return@AnimatedVisibility
        var mode by remember { mutableStateOf(FullPlayerPageMode.ARTWORK) }
        var showCoverPreview by remember { mutableStateOf(false) }
        var scrubPreviewFraction by remember { mutableStateOf<Float?>(null) }

        val dragOffsetY = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()

        BackHandler(enabled = true) {
            if (mode != FullPlayerPageMode.ARTWORK) {
                mode = FullPlayerPageMode.ARTWORK
            } else {
                onDismiss()
            }
        }

        val cornerRadius = ((dragOffsetY.value / 260f).coerceIn(0f, 1f) * 36f).dp
        val dismissScale = 1f - ((dragOffsetY.value / 2200f).coerceIn(0f, 0.06f))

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
            // Live 5-point AGSL Hyper Fluid Aurora Backdrop
            FluidAuroraBackground(
                atmosphere = atmosphere,
                isPlaying = playback.isPlaying,
                motionQuality = motionQuality,
                modifier = Modifier.fillMaxSize(),
            )

            // Serene velvet scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.16f),
                            0.5f to Color.Black.copy(alpha = 0.12f),
                            1.0f to Color.Black.copy(alpha = 0.36f),
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Top Drag Handle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        if (dragOffsetY.value > 200f) {
                                            onDismiss()
                                            dragOffsetY.snapTo(0f)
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
                        .padding(top = 10.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = 0.38f))
                            .applePressable(onClick = onDismiss)
                    )
                }

                // Upper Stage: Artwork / Lyrics / Queue
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260))) togetherWith
                            (fadeOut(tween(180)) + scaleOut(targetScale = 0.98f, animationSpec = tween(180)))
                    },
                    modifier = Modifier.weight(1f),
                    label = "fullPlayerStage",
                ) { currentMode ->
                    when (currentMode) {
                        FullPlayerPageMode.ARTWORK -> {
                            ArtworkHeroStage(
                                song = song,
                                isPlaying = playback.isPlaying,
                                isLiked = isLiked,
                                atmosphere = atmosphere,
                                onToggleLike = onToggleLike,
                                onOpenMore = { onOpenMoreSheet(song) },
                                onOpenLyrics = { mode = FullPlayerPageMode.LYRICS },
                                onOpenCoverPreview = { showCoverPreview = true },
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious,
                                onNavigateArtist = {
                                    song.artists.firstOrNull()?.mid?.let { mid ->
                                        onDismiss()
                                        onNavigateArtist(mid)
                                    }
                                },
                                onPullDown = { delta ->
                                    scope.launch { dragOffsetY.snapTo((dragOffsetY.value + delta).coerceAtLeast(0f)) }
                                },
                                onPullEnd = {
                                    scope.launch {
                                        if (dragOffsetY.value > 200f) {
                                            onDismiss()
                                            dragOffsetY.snapTo(0f)
                                        } else {
                                            dragOffsetY.animateTo(0f, OnduneSprings.SheetExpand)
                                        }
                                    }
                                },
                            )
                        }

                        FullPlayerPageMode.LYRICS -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                MusicOneLyricsHeader(
                                    song = song,
                                    isLiked = isLiked,
                                    onCoverClick = { mode = FullPlayerPageMode.ARTWORK },
                                    onToggleLike = onToggleLike,
                                )
                                AppleLyricsView(
                                    lyricsState = lyricsState,
                                    positionMs = positionMs,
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
                                    onCoverClick = { mode = FullPlayerPageMode.ARTWORK },
                                    onToggleLike = onToggleLike,
                                )
                                PlayerQueueView(
                                    playback = playback,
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

                // Persistent MusicOne + NeriPlayer Waveform Slider & 5-Button Transport Controls
                // Stays right at hand on BOTH Artwork and Lyrics screens!
                if (mode != FullPlayerPageMode.QUEUE) {
                    val safeDuration = playback.durationMs.coerceAtLeast(1L)
                    val liveFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                    val displayFraction = scrubPreviewFraction ?: liveFraction
                    val displayPosMs = (displayFraction * safeDuration).toLong()
                    val remainMs = (safeDuration - displayPosMs).coerceAtLeast(0L)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 26.dp),
                    ) {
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
                                color = Color.White.copy(alpha = if (scrubPreviewFraction != null) 0.96f else 0.62f),
                            )
                            Text(
                                text = "-${formatDurationMs(remainMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = if (scrubPreviewFraction != null) 0.96f else 0.62f),
                            )
                        }

                        playback.error?.let { err ->
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x55FF375F))
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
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

                        Spacer(Modifier.height(10.dp))

                        // MusicOne Clean 5-Button Transport Row: [Quality] [Prev] [Play/Pause] [Next] [Repeat]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Quality Pill
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .applePressable(pressedScale = 0.9f, onClick = onOpenQualitySheet)
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = playback.quality.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = Color.White.copy(alpha = 0.92f),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .applePressable(pressedScale = 0.82f, onClick = onSkipPrevious),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一首", tint = Color.White, modifier = Modifier.size(38.dp))
                            }

                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .applePressable(pressedScale = 0.86f, onClick = onTogglePlayPause),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (playback.isBuffering) {
                                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.8.dp, modifier = Modifier.size(30.dp))
                                } else {
                                    AnimatedContent(
                                        targetState = playback.isPlaying,
                                        transitionSpec = {
                                            (fadeIn(tween(140)) + scaleIn(initialScale = 0.7f)) togetherWith
                                                (fadeOut(tween(110)) + scaleOut(targetScale = 0.7f))
                                        },
                                        label = "heroPlayPause",
                                    ) { playing ->
                                        Icon(
                                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (playing) "暂停" else "播放",
                                            tint = Color.White,
                                            modifier = Modifier.size(44.dp),
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .applePressable(pressedScale = 0.82f, onClick = onSkipNext),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = Color.White, modifier = Modifier.size(38.dp))
                            }

                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .applePressable(pressedScale = 0.86f, onClick = onCycleRepeat),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (playback.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    contentDescription = "循环模式",
                                    tint = if (playback.repeatMode == RepeatMode.OFF) Color.White.copy(alpha = 0.52f) else Color.White,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                        }
                    }
                }

                // Bottom Minimal Dock
                FullPlayerBottomDock(
                    activeMode = mode,
                    hasSleepTimer = playback.sleepRemainingMs != null,
                    speed = playback.speed,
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
private fun ArtworkHeroStage(
    song: Song,
    isPlaying: Boolean,
    isLiked: Boolean,
    atmosphere: ArtworkAtmosphere,
    onToggleLike: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenCoverPreview: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onNavigateArtist: () -> Unit,
    onPullDown: (Float) -> Unit,
    onPullEnd: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val coverScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.85f,
        animationSpec = OnduneSprings.CoverLift,
        label = "coverLift",
    )
    val coverShadow by animateDpAsState(
        targetValue = if (isPlaying) 32.dp else 12.dp,
        label = "coverShadow",
    )
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.16f else 1.0f,
        animationSpec = OnduneSprings.Bouncy,
        label = "heartBounce",
    )

    // Horizontal swipe on cover to skip songs with 3D tilt!
    val swipeX = remember { Animatable(0f) }
    var rawSwipeX by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = onPullEnd,
                        onDragCancel = onPullEnd,
                        onVerticalDrag = { _, delta -> onPullDown(delta) },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            OnduneArtwork(
                url = song.coverUrl,
                contentDescription = song.title,
                shape = RoundedCornerShape(22.dp),
                borderWidth = 0.8.dp,
                borderColor = Color.White.copy(alpha = 0.22f),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = coverScale
                        scaleY = coverScale
                        translationX = swipeX.value
                        rotationZ = (swipeX.value / 42f).coerceIn(-6f, 6f)
                    }
                    .shadow(
                        elevation = coverShadow,
                        shape = RoundedCornerShape(22.dp),
                        ambientColor = atmosphere.accent.copy(alpha = 0.65f),
                        spotColor = Color.Black.copy(alpha = 0.7f),
                    )
                    .pointerInput(song.mid) {
                        detectTapGestures(
                            onTap = { onOpenLyrics() },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenCoverPreview()
                            },
                        )
                    }
                    .pointerInput(song.mid) {
                        detectHorizontalDragGestures(
                            onDragStart = { rawSwipeX = 0f },
                            onDragEnd = {
                                val d = rawSwipeX
                                rawSwipeX = 0f
                                scope.launch {
                                    if (d < -140f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSkipNext()
                                    } else if (d > 140f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSkipPrevious()
                                    }
                                    swipeX.animateTo(0f, OnduneSprings.Bouncy)
                                }
                            },
                            onDragCancel = {
                                rawSwipeX = 0f
                                scope.launch { swipeX.animateTo(0f, OnduneSprings.Snappy) }
                            },
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                rawSwipeX += amount
                                scope.launch { swipeX.snapTo(exponentialRubberBand(rawSwipeX, 90f)) }
                            },
                        )
                    },
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp, fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = song.artistLine,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.applePressable(pressedScale = 0.98f, onClick = onNavigateArtist),
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .applePressable(pressedScale = 0.84f, onClick = onToggleLike),
                contentAlignment = Alignment.Center,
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
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .applePressable(pressedScale = 0.86f, onClick = onOpenMore),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = "更多", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun MusicOneLyricsHeader(
    song: Song,
    isLiked: Boolean,
    onCoverClick: () -> Unit,
    onToggleLike: () -> Unit,
) {
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.15f else 1.0f,
        animationSpec = OnduneSprings.Bouncy,
        label = "lyricHeaderHeart",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OnduneArtwork(
            url = song.coverUrl,
            contentDescription = song.title,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .size(54.dp)
                .shadow(12.dp, RoundedCornerShape(12.dp))
                .applePressable(pressedScale = 0.92f, onClick = onCoverClick),
        )
        Spacer(Modifier.width(14.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .applePressable(pressedScale = 0.98f, onClick = onCoverClick),
        ) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.artistLine,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .applePressable(pressedScale = 0.84f, onClick = onToggleLike),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isLiked) "取消喜欢" else "喜欢",
                tint = if (isLiked) Color(0xFFFF5A79) else Color.White.copy(alpha = 0.82f),
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = heartScale
                        scaleY = heartScale
                    },
            )
        }
    }
}

@Composable
private fun PlayerQueueView(
    playback: PlaybackState,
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
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QueueModePill(
                icon = Icons.Rounded.Shuffle,
                label = if (playback.shuffle) "随机已开" else "随机播放",
                active = playback.shuffle,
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
                onClick = onCycleRepeat,
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = "待播队列 · ${playback.queue.size} 首",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(playback.queue, key = { idx, item -> "${item.mid}_$idx" }) { index, item ->
                val isCurrent = index == playback.queueIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCurrent) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
                        .applePressable(pressedScale = 0.98f, onClick = { onJumpToIndex(index) })
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(44.dp)) {
                        OnduneArtwork(
                            url = item.coverUrl,
                            contentDescription = item.title,
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(9.dp))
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
                            color = Color.White.copy(alpha = 0.66f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (index > 0) {
                        IconButton(onClick = { onMoveItem(index, index - 1) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "上移", tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
                        }
                    }
                    if (index < playback.queue.lastIndex) {
                        IconButton(onClick = { onMoveItem(index, index + 1) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "下移", tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
                        }
                    }
                    if (!isCurrent || playback.queue.size > 1) {
                        IconButton(onClick = { onRemoveItem(index) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "移除", tint = Color.White.copy(alpha = 0.66f), modifier = Modifier.size(16.dp))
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.10f))
            .border(0.5.dp, Color.White.copy(alpha = if (active) 0.38f else 0.16f), RoundedCornerShape(14.dp))
            .applePressable(pressedScale = 0.95f, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun FullPlayerBottomDock(
    activeMode: FullPlayerPageMode,
    hasSleepTimer: Boolean,
    speed: Float,
    onToggleLyrics: () -> Unit,
    onOpenAudioFx: () -> Unit,
    onOpenComments: () -> Unit,
    onToggleQueue: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 12.dp),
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
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Color.White.copy(alpha = 0.24f) else Color.Transparent)
            .applePressable(pressedScale = 0.88f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color.White else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(24.dp),
        )
    }
}
