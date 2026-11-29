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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.onSizeChanged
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
import app.ondune.music.ui.graphics.FluidAuroraBackground
import app.ondune.music.ui.graphics.OnduneArtwork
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
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(360),
        ) + fadeIn(tween(220)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(300),
        ) + fadeOut(tween(200)),
    ) {
        val song = playback.song ?: return@AnimatedVisibility
        var mode by remember { mutableStateOf(FullPlayerPageMode.ARTWORK) }
        val dragOffsetY = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()

        BackHandler(enabled = true) {
            if (mode != FullPlayerPageMode.ARTWORK) {
                mode = FullPlayerPageMode.ARTWORK
            } else {
                onDismiss()
            }
        }

        val cornerRadius = ((dragOffsetY.value / 280f).coerceIn(0f, 1f) * 34f).dp
        val dismissScale = 1f - ((dragOffsetY.value / 2400f).coerceIn(0f, 0.06f))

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
            // Live GPU AGSL fluid aurora backdrop
            FluidAuroraBackground(
                atmosphere = atmosphere,
                isPlaying = playback.isPlaying,
                motionQuality = motionQuality,
                modifier = Modifier.fillMaxSize(),
            )

            // Subtle dark gradient scrim for consistent text contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.20f),
                            0.5f to Color.Black.copy(alpha = 0.14f),
                            1.0f to Color.Black.copy(alpha = 0.42f),
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Top Drag Handle Area (pull down anywhere on handle to dismiss)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        if (dragOffsetY.value > 220f) {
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
                                onVerticalDrag = { _, dragAmount ->
                                    scope.launch {
                                        val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                        dragOffsetY.snapTo(next)
                                    }
                                },
                            )
                        }
                        .padding(top = 10.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = 0.36f))
                            .applePressable(onClick = onDismiss)
                    )
                }

                // Main Content Area transitioning between Artwork / Lyrics / Queue
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260))) togetherWith
                            (fadeOut(tween(180)) + scaleOut(targetScale = 0.98f, animationSpec = tween(180)))
                    },
                    modifier = Modifier.weight(1f),
                    label = "fullPlayerMode",
                ) { currentMode ->
                    when (currentMode) {
                        FullPlayerPageMode.ARTWORK -> {
                            ArtworkPlayerBody(
                                song = song,
                                playback = playback,
                                positionMs = positionMs,
                                isLiked = isLiked,
                                atmosphere = atmosphere,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious,
                                onSeekTo = onSeekTo,
                                onToggleLike = onToggleLike,
                                onOpenQualitySheet = onOpenQualitySheet,
                                onOpenMoreSheet = { onOpenMoreSheet(song) },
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
                                        if (dragOffsetY.value > 220f) {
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
                                CompactNowPlayingHeader(
                                    song = song,
                                    isPlaying = playback.isPlaying,
                                    onCoverClick = { mode = FullPlayerPageMode.ARTWORK },
                                    onTogglePlayPause = onTogglePlayPause,
                                    onMoreClick = { onOpenMoreSheet(song) },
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
                                CompactNowPlayingHeader(
                                    song = song,
                                    isPlaying = playback.isPlaying,
                                    onCoverClick = { mode = FullPlayerPageMode.ARTWORK },
                                    onTogglePlayPause = onTogglePlayPause,
                                    onMoreClick = { onOpenMoreSheet(song) },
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

                // Bottom Apple Music Dock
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
    }
}

@Composable
private fun ArtworkPlayerBody(
    song: Song,
    playback: PlaybackState,
    positionMs: Long,
    isLiked: Boolean,
    atmosphere: ArtworkAtmosphere,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleLike: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onOpenMoreSheet: () -> Unit,
    onNavigateArtist: () -> Unit,
    onPullDown: (Float) -> Unit,
    onPullEnd: () -> Unit,
) {
    val coverScale by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1.0f else 0.84f,
        animationSpec = OnduneSprings.CoverLift,
        label = "coverLiftScale",
    )
    val coverShadow by animateDpAsState(
        targetValue = if (playback.isPlaying) 32.dp else 12.dp,
        label = "coverShadow",
    )
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.15f else 1.0f,
        animationSpec = OnduneSprings.Bouncy,
        label = "heartBounce",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Cover Art Hero with vertical pull-to-dismiss
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = onPullEnd,
                        onDragCancel = onPullEnd,
                        onVerticalDrag = { _, dragAmount -> onPullDown(dragAmount) },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            OnduneArtwork(
                url = song.coverUrl,
                contentDescription = song.title,
                shape = RoundedCornerShape(20.dp),
                borderWidth = 0.8.dp,
                borderColor = Color.White.copy(alpha = 0.22f),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = coverScale
                        scaleY = coverScale
                    }
                    .shadow(
                        elevation = coverShadow,
                        shape = RoundedCornerShape(20.dp),
                        ambientColor = atmosphere.accent.copy(alpha = 0.65f),
                        spotColor = Color.Black.copy(alpha = 0.72f),
                    ),
            )
        }

        Spacer(Modifier.height(16.dp))

        // Song Info + Heart + More
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                    ),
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
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = heartScale
                            scaleY = heartScale
                        },
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .applePressable(pressedScale = 0.86f, onClick = onOpenMoreSheet),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "更多操作",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // Apple Music Interactive Scrubbing Slider
        AppleScrubBar(
            positionMs = positionMs,
            durationMs = playback.durationMs,
            qualityLabel = playback.quality.shortLabel,
            errorText = playback.error?.let { it.kind.toFriendlyMessage(it.detail) },
            onSeekTo = onSeekTo,
            onQualityClick = onOpenQualitySheet,
        )

        Spacer(Modifier.height(20.dp))

        // Tactile Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .applePressable(pressedScale = 0.82f, onClick = onSkipPrevious),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "上一首",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .applePressable(pressedScale = 0.86f, onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                if (playback.isBuffering) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp),
                    )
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
                            modifier = Modifier.size(48.dp),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .applePressable(pressedScale = 0.82f, onClick = onSkipNext),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "下一首",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }
        }

        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun AppleScrubBar(
    positionMs: Long,
    durationMs: Long,
    qualityLabel: String,
    errorText: String?,
    onSeekTo: (Long) -> Unit,
    onQualityClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableIntStateOf(1) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val liveFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayFraction = if (isDragging) dragFraction else liveFraction
    val displayPositionMs = (displayFraction * safeDuration).toLong()
    val remainingMs = (safeDuration - displayPositionMs).coerceAtLeast(0L)

    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 11.dp else 5.dp,
        label = "scrubTrackHeight",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(safeDuration) {
                    detectTapGestures { offset ->
                        val fraction = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSeekTo((fraction * safeDuration).toLong())
                    }
                }
                .pointerInput(safeDuration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onDragEnd = {
                            onSeekTo((dragFraction * safeDuration).toLong())
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            dragFraction = (change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                        },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayFraction)
                        .height(trackHeight)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (isDragging) Color.White else Color.White.copy(alpha = 0.85f)
                        )
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDurationMs(displayPositionMs),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = if (isDragging) 0.95f else 0.62f),
            )
            // Apple Music Lossless / Quality Badge centered between timestamps
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(8.dp))
                    .applePressable(pressedScale = 0.92f, onClick = onQualityClick)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    text = qualityLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = Color.White.copy(alpha = 0.92f),
                )
            }
            Text(
                text = "-${formatDurationMs(remainingMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = if (isDragging) 0.95f else 0.62f),
            )
        }

        if (!errorText.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x55FF375F))
                    .border(0.5.dp, Color(0x88FF6B8A), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CompactNowPlayingHeader(
    song: Song,
    isPlaying: Boolean,
    onCoverClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onMoreClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OnduneArtwork(
            url = song.coverUrl,
            contentDescription = song.title,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .size(48.dp)
                .shadow(10.dp, RoundedCornerShape(10.dp))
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
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artistLine,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onTogglePlayPause) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "暂停" else "播放",
                tint = Color.White,
                modifier = Modifier.size(28.dp),
            )
        }
        IconButton(onClick = onMoreClick) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "更多",
                tint = Color.White.copy(alpha = 0.85f),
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
            verticalAlignment = Alignment.CenterVertically,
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
            itemsIndexed(
                items = playback.queue,
                key = { idx, item -> "${item.mid}_$idx" },
            ) { index, item ->
                val isCurrent = index == playback.queueIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isCurrent) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f)
                        )
                        .applePressable(pressedScale = 0.98f, onClick = { onJumpToIndex(index) })
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(44.dp)) {
                        OnduneArtwork(
                            url = item.coverUrl,
                            contentDescription = item.title,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(8.dp))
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
                        IconButton(onClick = { onMoveItem(index, index - 1) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "上移", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                        }
                    }
                    if (index < playback.queue.lastIndex) {
                        IconButton(onClick = { onMoveItem(index, index + 1) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "下移", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                        }
                    }
                    if (!isCurrent || playback.queue.size > 1) {
                        IconButton(onClick = { onRemoveItem(index) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "移出队列", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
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
            .background(if (active) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.10f))
            .border(0.5.dp, Color.White.copy(alpha = if (active) 0.4f else 0.16f), RoundedCornerShape(14.dp))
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
            .padding(horizontal = 32.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockIconButton(
            icon = Icons.Rounded.Lyrics,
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
