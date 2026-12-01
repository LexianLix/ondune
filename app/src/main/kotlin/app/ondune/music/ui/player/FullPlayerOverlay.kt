package app.ondune.music.ui.player

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.core.model.RepeatMode
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.AnimatedEqualizerBars
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.graphics.FluidAuroraBackground
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.OnduneWaveformSlider
import app.ondune.music.ui.state.LyricsUiState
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
import kotlin.math.abs
import kotlin.math.roundToInt

enum class FullPlayerPageMode { TURNTABLE, LYRICS, QUEUE }

/**
 * Ondune's SOLE signature FullPlayer:
 * - Physical Album Sleeve + AGSL Translucent Liquid-Filled Vinyl + Mechanical Tonearm (Image 2)
 * - Exact FLIP coordinate TransformOrigin blooming directly out of the MiniPlayer cover
 * - Ultra-clean, zero-border controls & automatic wide Landscape studio layout
 */
@Composable
fun FullPlayerOverlay(
    visible: Boolean,
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    isLiked: Boolean,
    atmosphere: ArtworkAtmosphere,
    miniCoverBounds: Rect?,
    lyricAlign: LyricAlignMode,
    lyricFontScale: LyricFontScale,
    motionQuality: MotionQuality,
    lyricsState: LyricsUiState,
    lyricOffsetMs: Long,
    showTranslation: Boolean,
    showRomanization: Boolean,
    onDismiss: () -> Unit,
    onOpenCdShelf: () -> Unit,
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

    // Exact FLIP coordinate hero origin anchored to the live MiniPlayer cover rectangle
    val heroOrigin = remember(miniCoverBounds, screenWpx, screenHpx) {
        if (miniCoverBounds != null && miniCoverBounds.width > 4f) {
            val px = (miniCoverBounds.center.x / screenWpx).coerceIn(0.06f, 0.94f)
            val py = (miniCoverBounds.center.y / screenHpx).coerceIn(0.10f, 0.96f)
            TransformOrigin(px, py)
        } else {
            TransformOrigin(0.16f, 0.93f)
        }
    }

    AnimatedVisibility(
        visible = visible && playback.song != null,
        enter = scaleIn(
            initialScale = 0.16f,
            transformOrigin = heroOrigin,
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f),
        ) + fadeIn(tween(180)),
        exit = scaleOut(
            targetScale = 0.16f,
            transformOrigin = heroOrigin,
            animationSpec = spring(dampingRatio = 0.90f, stiffness = 430f),
        ) + fadeOut(tween(170)),
    ) {
        val song = playback.song ?: return@AnimatedVisibility
        BackHandler(enabled = visible, onBack = onDismiss)

        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        var pageMode by remember { mutableStateOf(FullPlayerPageMode.TURNTABLE) }
        val dragOffsetY = remember { Animatable(0f) }
        val playerHazeState = remember { HazeState() }
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        LaunchedEffect(visible) {
            if (visible) {
                dragOffsetY.snapTo(0f)
                onDragProgressChanged(0f)
            }
        }

        val dragScale = (1f - (dragOffsetY.value / 2400f).coerceIn(0f, 0.11f))
        val cornerDp = ((dragOffsetY.value / 14f).coerceIn(0f, 34f)).dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                .graphicsLayer {
                    scaleX = dragScale
                    scaleY = dragScale
                }
                .clip(RoundedCornerShape(cornerDp))
                .background(Color(0xFF1A1C21)),
        ) {
            // Subtle matte studio backdrop with gentle fluid cover color infusion
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(playerHazeState),
            ) {
                FluidAuroraBackground(
                    atmosphere = atmosphere,
                    isPlaying = playback.isPlaying,
                    motionQuality = motionQuality,
                    modifier = Modifier.fillMaxSize(),
                )
                // Studio graphite gallery gradient (calibrated to Image 2 contrast so translucent acrylic vinyl pops!)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                0.0f to Color(0x8A4E525A),
                                0.48f to Color(0xBD292C33),
                                1.0f to Color(0xE816181D),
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
                // Ultra-clean borderless top bar (drag down anywhere on header to dismiss)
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
                                .width(34.dp)
                                .height(3.5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.24f)),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .applePressable(pressedScale = 0.88f, onClick = onDismiss),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "收起播放器",
                                    tint = Color.White.copy(alpha = 0.84f),
                                    modifier = Modifier.size(28.dp),
                                )
                            }

                            MinimalModeTabs(
                                current = pageMode,
                                onSelect = { pageMode = it },
                            )

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .applePressable(pressedScale = 0.88f, onClick = onOpenCdShelf),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Album,
                                    contentDescription = "3D 唱片架",
                                    tint = Color.White.copy(alpha = 0.84f),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }

                // Main Content Stage
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AnimatedContent(
                        targetState = pageMode,
                        transitionSpec = {
                            fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                        },
                        label = "playerPage",
                    ) { mode ->
                        when (mode) {
                            FullPlayerPageMode.TURNTABLE -> {
                                if (isLandscape) {
                                    // Wide Landscape Studio Turntable Stage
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
                                        onTogglePlayPause = onTogglePlayPause,
                                        onSkipNext = onSkipNext,
                                        onSkipPrevious = onSkipPrevious,
                                        onSeekTo = onSeekTo,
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
                                        onRetryLyrics = onRetryLyrics,
                                    )
                                } else {
                                    // Portrait Faithful Image-2 Interlocking Turntable Stage
                                    PortraitVinylStage(
                                        song = song,
                                        playback = playback,
                                        positionMsFlow = positionMsFlow,
                                        isLiked = isLiked,
                                        atmosphere = atmosphere,
                                        lyricsState = lyricsState,
                                        lyricOffsetMs = lyricOffsetMs,
                                        richMotion = motionQuality == MotionQuality.RICH,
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
                                        onOpenLyrics = { pageMode = FullPlayerPageMode.LYRICS },
                                        onNavigateArtist = {
                                            song.artists.firstOrNull()?.mid?.let { mid ->
                                                onDismiss()
                                                onNavigateArtist(mid)
                                            }
                                        },
                                        onSeekTo = onSeekTo,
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
                                    // Quiet compact track header above full-screen 120fps lyrics
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OnduneArtwork(
                                            url = song.coverUrl,
                                            contentDescription = song.title,
                                            shape = RoundedCornerShape(8.dp),
                                            borderWidth = 0.dp,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .applePressable(pressedScale = 0.92f) { pageMode = FullPlayerPageMode.TURNTABLE },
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
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .applePressable(pressedScale = 0.85f, onClick = onToggleLike),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = "喜欢",
                                                tint = if (isLiked) Color(0xFFFF375F) else Color.White.copy(alpha = 0.72f),
                                                modifier = Modifier.size(21.dp),
                                            )
                                        }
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
                                            onRetry = onRetryLyrics,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }

                                    // Compact borderless playback bar at bottom of lyrics
                                    BorderlessTransportDeck(
                                        playback = playback,
                                        positionMsFlow = positionMsFlow,
                                        atmosphere = atmosphere,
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
    lyricOffsetMs: Long,
    richMotion: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenLyrics: () -> Unit,
    onNavigateArtist: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onOpenAudioFxSheet: () -> Unit,
    onOpenCommentsSheet: () -> Unit,
    onOpenMoreSheet: () -> Unit,
) {
    val swipeShift = remember { Animatable(0f) }
    val swipeScope = rememberCoroutineScope()
    var swipeDragX by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.35f))

        // THE SOLE SIGNATURE STAGE: Edge-to-edge HUGE Image-2 Interlocking Sleeve + Translucent Liquid Vinyl + Tonearm
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = swipeShift.value }
                .pointerInput(song.mid) {
                    detectHorizontalDragGestures(
                        onDragStart = { swipeDragX = 0f },
                        onDragEnd = {
                            val d = swipeDragX
                            swipeDragX = 0f
                            swipeScope.launch {
                                when {
                                    d < -95f -> onSkipNext()
                                    d > 95f -> onSkipPrevious()
                                }
                                swipeShift.animateTo(0f, OnduneSprings.Snappy)
                            }
                        },
                        onDragCancel = {
                            swipeDragX = 0f
                            swipeScope.launch { swipeShift.animateTo(0f, OnduneSprings.Snappy) }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            swipeDragX += dragAmount
                            swipeScope.launch {
                                swipeShift.snapTo((swipeDragX * 0.34f).coerceIn(-68f, 68f))
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            LiquidVinylTurntableStage(
                song = song,
                atmosphere = atmosphere,
                isPlaying = playback.isPlaying,
                richMotion = richMotion,
                onTogglePlayPause = onTogglePlayPause,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.weight(0.45f))

        // Borderless Song Title + Artist + Heart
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
                Spacer(Modifier.height(3.dp))
                Text(
                    text = song.artistLine,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.64f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.applePressable(pressedScale = 0.97f, onClick = onNavigateArtist),
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .applePressable(pressedScale = 0.84f, onClick = onToggleLike),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "喜欢",
                    tint = if (isLiked) Color(0xFFFF375F) else Color.White.copy(alpha = 0.76f),
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Subtle borderless 1-line live lyric preview (tap to enter 120fps full-screen Lyrics!)
        InlineActiveLyricPreview(
            lyricsState = lyricsState,
            positionMsFlow = positionMsFlow,
            lyricOffsetMs = lyricOffsetMs,
            onClick = onOpenLyrics,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp),
        )

        Spacer(Modifier.height(12.dp))

        // Error banner if playback failed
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

        // Ultra-clean borderless transport deck
        BorderlessTransportDeck(
            playback = playback,
            positionMsFlow = positionMsFlow,
            atmosphere = atmosphere,
            compact = false,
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

@Composable
private fun LandscapeVinylStudioStage(
    song: Song,
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    isLiked: Boolean,
    atmosphere: ArtworkAtmosphere,
    lyricsState: LyricsUiState,
    lyricOffsetMs: Long,
    showTranslation: Boolean,
    showRomanization: Boolean,
    lyricFontScale: LyricFontScale,
    richMotion: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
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
    onRetryLyrics: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left 54%: Huge Gallery-Scale Image-2 Turntable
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
                onTogglePlayPause = onTogglePlayPause,
                modifier = Modifier.fillMaxWidth(0.95f),
            )
        }

        Spacer(Modifier.width(16.dp))

        // Right 46%: Title + Live 120fps Synced Lyrics + Compact Borderless Controls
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
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .applePressable(pressedScale = 0.85f, onClick = onToggleLike),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "喜欢",
                        tint = if (isLiked) Color(0xFFFF375F) else Color.White.copy(alpha = 0.74f),
                        modifier = Modifier.size(21.dp),
                    )
                }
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
                    onRetry = onRetryLyrics,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            BorderlessTransportDeck(
                playback = playback,
                positionMsFlow = positionMsFlow,
                atmosphere = atmosphere,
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
            targetState = activeText ?: "轻触查看逐字歌词",
            transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
            label = "inlineLyric",
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = if (activeText != null) 0.72f else 0.36f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MinimalModeTabs(
    current: FullPlayerPageMode,
    onSelect: (FullPlayerPageMode) -> Unit,
) {
    val items = listOf(
        FullPlayerPageMode.TURNTABLE to "唱片",
        FullPlayerPageMode.LYRICS to "歌词",
        FullPlayerPageMode.QUEUE to "队列",
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (mode, label) ->
            val active = mode == current
            val indicatorW by animateDpAsState(
                targetValue = if (active) 16.dp else 0.dp,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                label = "tabInd",
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .applePressable(pressedScale = 0.92f) { onSelect(mode) }
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                    ),
                    color = Color.White.copy(alpha = if (active) 0.98f else 0.46f),
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(indicatorW)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f)),
                )
            }
        }
    }
}

@Composable
private fun BorderlessTransportDeck(
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    atmosphere: ArtworkAtmosphere,
    compact: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onOpenAudioFxSheet: () -> Unit,
    onOpenCommentsSheet: () -> Unit,
    onOpenMoreSheet: () -> Unit,
) {
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val durationMs = playback.durationMs.coerceAtLeast(1L)
    var scrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    val progress = if (scrubbing) scrubFraction else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val displayPos = if (scrubbing) (scrubFraction * durationMs).toLong() else positionMs

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 18.dp else 26.dp, vertical = if (compact) 6.dp else 10.dp),
    ) {
        OnduneWaveformSlider(
            value = progress,
            isPlaying = playback.isPlaying,
            isBuffering = playback.isBuffering,
            activeColor = Color.White,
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
            Text(
                text = formatDurationMs(displayPos),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.56f),
            )
            Text(
                text = formatDurationMs(playback.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.56f),
            )
        }

        Spacer(Modifier.height(if (compact) 6.dp else 14.dp))

        // Main transport row (completely borderless!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            QuietIconAction(
                icon = Icons.Rounded.Shuffle,
                contentDescription = "随机播放",
                tint = if (playback.shuffle) Color.White else Color.White.copy(alpha = 0.42f),
                iconSize = 21.dp,
                onClick = onToggleShuffle,
            )
            QuietIconAction(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "上一首",
                tint = Color.White.copy(alpha = 0.94f),
                iconSize = 36.dp,
                onClick = onSkipPrevious,
            )

            // Crisp pure white circular play/pause focal button
            Box(
                modifier = Modifier
                    .size(if (compact) 54.dp else 66.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .applePressable(pressedScale = 0.88f, onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                if (playback.isBuffering) {
                    CircularProgressIndicator(
                        color = Color(0xFF14161B),
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playback.isPlaying) "暂停" else "播放",
                        tint = Color(0xFF14161B),
                        modifier = Modifier.size(if (compact) 28.dp else 34.dp),
                    )
                }
            }

            QuietIconAction(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "下一首",
                tint = Color.White.copy(alpha = 0.94f),
                iconSize = 36.dp,
                onClick = onSkipNext,
            )

            val repeatIcon = if (playback.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
            QuietIconAction(
                icon = repeatIcon,
                contentDescription = "循环模式",
                tint = if (playback.repeatMode != RepeatMode.OFF) Color.White else Color.White.copy(alpha = 0.42f),
                iconSize = 21.dp,
                onClick = onCycleRepeat,
            )
        }

        if (!compact) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = playback.quality.shortLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                    ),
                    color = Color.White.copy(alpha = 0.70f),
                    modifier = Modifier
                        .applePressable(pressedScale = 0.90f, onClick = onOpenQualitySheet)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                )
                QuietIconAction(
                    icon = Icons.Rounded.GraphicEq,
                    contentDescription = "32-bit DSP 音效",
                    tint = if (playback.equalizerPreset != null) Color.White else Color.White.copy(alpha = 0.68f),
                    iconSize = 21.dp,
                    onClick = onOpenAudioFxSheet,
                )
                QuietIconAction(
                    icon = Icons.AutoMirrored.Rounded.Chat,
                    contentDescription = "评论",
                    tint = Color.White.copy(alpha = 0.68f),
                    iconSize = 20.dp,
                    onClick = onOpenCommentsSheet,
                )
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
    iconSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .applePressable(pressedScale = 0.85f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun PlayerQueueView(
    playback: PlaybackState,
    onJumpToIndex: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    val queue = playback.queue
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "待播清单 · ${queue.size} 首",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
            Text(
                text = if (playback.shuffle) "随机播放" else "顺序播放",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.56f),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(queue, key = { idx, item -> "${idx}_${item.mid}" }) { idx, item ->
                val isCurrent = idx == playback.queueIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCurrent) Color.White.copy(alpha = 0.12f) else Color.Transparent)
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
                    if (idx > 0) {
                        QuietIconAction(
                            icon = Icons.Rounded.ArrowUpward,
                            contentDescription = "上移",
                            tint = Color.White.copy(alpha = 0.52f),
                            iconSize = 18.dp,
                            onClick = { onMove(idx, idx - 1) },
                        )
                    }
                    if (idx < queue.lastIndex) {
                        QuietIconAction(
                            icon = Icons.Rounded.ArrowDownward,
                            contentDescription = "下移",
                            tint = Color.White.copy(alpha = 0.52f),
                            iconSize = 18.dp,
                            onClick = { onMove(idx, idx + 1) },
                        )
                    }
                    QuietIconAction(
                        icon = Icons.Rounded.Close,
                        contentDescription = "移除",
                        tint = Color.White.copy(alpha = 0.45f),
                        iconSize = 18.dp,
                        onClick = { onRemove(idx) },
                    )
                }
            }
        }
    }
}
