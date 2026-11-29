package app.ondune.music.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import app.ondune.music.ui.graphics.LiquidGlassSurface
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.OnduneWaveformSlider
import app.ondune.music.ui.state.LyricsUiState
import app.ondune.music.ui.theme.LyricAlignMode
import app.ondune.music.ui.theme.LyricFontScale
import app.ondune.music.ui.theme.MotionQuality
import app.ondune.music.ui.theme.OnduneSprings
import app.ondune.music.ui.theme.PlayerStyle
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

/**
 * Ultra-clean, borderless, immersive FullPlayer with:
 * - Bottom-left expand/collapse transition anchored to the MiniPlayer capsule
 * - Zero cluttered boxes/borders so album artwork and lyrics breathe freely
 * - 4 truly distinct switchable styles: Aurora Cover / Mechanical Vinyl / True Full-Bleed Poster / 50-50 Split Cover+Lyrics
 */
@Composable
fun FullPlayerOverlay(
    visible: Boolean,
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    isLiked: Boolean,
    atmosphere: ArtworkAtmosphere,
    playerStyle: PlayerStyle,
    lyricAlign: LyricAlignMode,
    lyricFontScale: LyricFontScale,
    motionQuality: MotionQuality,
    lyricsState: LyricsUiState,
    lyricOffsetMs: Long,
    showTranslation: Boolean,
    showRomanization: Boolean,
    onDismiss: () -> Unit,
    onSelectPlayerStyle: (PlayerStyle) -> Unit,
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
    // Signature bottom-left expand/collapse transition originating directly from the FloatingMiniPlayer!
    val miniOrigin = TransformOrigin(0.20f, 0.94f)
    AnimatedVisibility(
        visible = visible && playback.song != null,
        enter = scaleIn(
            initialScale = 0.22f,
            transformOrigin = miniOrigin,
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f),
        ) + fadeIn(tween(180)),
        exit = scaleOut(
            targetScale = 0.22f,
            transformOrigin = miniOrigin,
            animationSpec = spring(dampingRatio = 0.90f, stiffness = 430f),
        ) + fadeOut(tween(170)),
    ) {
        val song = playback.song ?: return@AnimatedVisibility
        var mode by remember { mutableStateOf(FullPlayerPageMode.ARTWORK) }
        var showStyleBar by remember { mutableStateOf(false) }
        var showCoverPreview by remember { mutableStateOf(false) }

        val playerHazeState = remember { HazeState() }
        val dragOffsetY = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()

        LaunchedEffect(dragOffsetY.value) {
            onDragProgressChanged((dragOffsetY.value / 720f).coerceIn(0f, 1f))
        }

        BackHandler(enabled = true) {
            when {
                showStyleBar -> showStyleBar = false
                mode != FullPlayerPageMode.ARTWORK -> mode = FullPlayerPageMode.ARTWORK
                else -> onDismiss()
            }
        }

        val cornerRadius = ((dragOffsetY.value / 150f).coerceIn(0f, 1f) * 38f).dp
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

        val isPosterArtwork = mode == FullPlayerPageMode.ARTWORK && playerStyle == PlayerStyle.FULL_BLEED_POSTER
        val posterBreath = rememberInfiniteTransition(label = "posterZoom")
        val posterScale by posterBreath.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(tween(9500, easing = FastOutSlowInEasing), AnimRepeatMode.Reverse),
            label = "posterScale",
        )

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
            // Immersive Backdrop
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
                if (isPosterArtwork && !song.coverUrl.isNullOrBlank()) {
                    // TRUE Full-Bleed Edge-to-Edge Album Poster (completely unobstructed upper 65%!)
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(song.coverUrl)
                            .crossfade(550)
                            .build(),
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = if (playback.isPlaying) posterScale else 1.0f
                                scaleX = s
                                scaleY = s
                            },
                    )
                    // Delicate soft top/bottom scrim only where white typography sits — leaves the full artwork vivid!
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.28f),
                                    0.14f to Color.Transparent,
                                    0.56f to Color.Transparent,
                                    0.78f to Color.Black.copy(alpha = 0.46f),
                                    1.0f to Color.Black.copy(alpha = 0.72f),
                                )
                            )
                    )
                } else {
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
                                .blur(72.dp)
                                .graphicsLayer { alpha = 0.26f },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.20f),
                                    0.50f to Color.Black.copy(alpha = 0.12f),
                                    1.0f to Color.Black.copy(alpha = 0.42f),
                                )
                            )
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Ultra-Clean Borderless Top Bar (no heavy circle borders!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(verticalDismissModifier)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .applePressable(pressedScale = 0.84f, onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "收起播放器",
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    // Minimal borderless text tabs with luminous indicator dot
                    MinimalModeTabs(
                        mode = mode,
                        onSelectMode = { mode = it },
                    )

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .applePressable(pressedScale = 0.84f) { showStyleBar = !showStyleBar },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesomeMosaic,
                            contentDescription = "切换播放器风格",
                            tint = if (showStyleBar) Color(0xFF7DD3FC) else Color.White.copy(alpha = 0.86f),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                // Subtle Floating 4-Style Picker Strip (only visible when toggled!)
                AnimatedVisibility(
                    visible = showStyleBar,
                    enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
                ) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        hazeState = playerHazeState,
                        darkGlass = true,
                        borderWidth = 0.6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            PlayerStyle.entries.forEach { candidate ->
                                val selected = candidate == playerStyle
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(if (selected) Color.White.copy(alpha = 0.24f) else Color.Transparent)
                                        .applePressable(pressedScale = 0.92f) {
                                            onSelectPlayerStyle(candidate)
                                            mode = FullPlayerPageMode.ARTWORK
                                            showStyleBar = false
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = candidate.shortLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.68f),
                                    )
                                }
                            }
                        }
                    }
                }

                // Main Immersive Stage: 4 Distinct Styles / Fullscreen Lyrics / Queue
                AnimatedContent(
                    targetState = mode to playerStyle,
                    transitionSpec = {
                        (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240))) togetherWith
                            (fadeOut(tween(170)) + scaleOut(targetScale = 0.98f, animationSpec = tween(170)))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .then(if (mode == FullPlayerPageMode.ARTWORK && playerStyle != PlayerStyle.SPLIT_LYRIC_STAGE) verticalDismissModifier else Modifier),
                    label = "fullPlayerStage",
                ) { (currentMode, activeStyle) ->
                    when (currentMode) {
                        FullPlayerPageMode.ARTWORK -> {
                            when (activeStyle) {
                                PlayerStyle.AURORA_GLASS -> AuroraMinimalCoverStage(
                                    song = song,
                                    queue = playback.queue.ifEmpty { listOf(song) },
                                    queueIndex = playback.queueIndex.coerceAtLeast(0),
                                    isPlaying = playback.isPlaying,
                                    isLiked = isLiked,
                                    qualityLabel = playback.quality.shortLabel,
                                    atmosphere = atmosphere,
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

                                PlayerStyle.VINYL_TURNTABLE -> VinylTurntableStage(
                                    song = song,
                                    isPlaying = playback.isPlaying,
                                    isLiked = isLiked,
                                    qualityLabel = playback.quality.shortLabel,
                                    atmosphere = atmosphere,
                                    lyricsState = lyricsState,
                                    positionMsFlow = positionMsFlow,
                                    lyricOffsetMs = lyricOffsetMs,
                                    onToggleLike = onToggleLike,
                                    onOpenMore = { onOpenMoreSheet(song) },
                                    onOpenQuality = onOpenQualitySheet,
                                    onOpenLyrics = { mode = FullPlayerPageMode.LYRICS },
                                    onOpenCoverPreview = { showCoverPreview = true },
                                    onNavigateArtist = {
                                        song.artists.firstOrNull()?.mid?.let { mid ->
                                            onDismiss()
                                            onNavigateArtist(mid)
                                        }
                                    },
                                )

                                PlayerStyle.FULL_BLEED_POSTER -> TrueFullBleedPosterStage(
                                    song = song,
                                    isLiked = isLiked,
                                    qualityLabel = playback.quality.shortLabel,
                                    lyricsState = lyricsState,
                                    positionMsFlow = positionMsFlow,
                                    lyricOffsetMs = lyricOffsetMs,
                                    onToggleLike = onToggleLike,
                                    onOpenMore = { onOpenMoreSheet(song) },
                                    onOpenQuality = onOpenQualitySheet,
                                    onOpenLyrics = { mode = FullPlayerPageMode.LYRICS },
                                    onOpenCoverPreview = { showCoverPreview = true },
                                    onNavigateArtist = {
                                        song.artists.firstOrNull()?.mid?.let { mid ->
                                            onDismiss()
                                            onNavigateArtist(mid)
                                        }
                                    },
                                )

                                PlayerStyle.SPLIT_LYRIC_STAGE -> TrueSplitCoverAndLyricStage(
                                    song = song,
                                    isPlaying = playback.isPlaying,
                                    playbackSpeed = playback.speed,
                                    isLiked = isLiked,
                                    qualityLabel = playback.quality.shortLabel,
                                    atmosphere = atmosphere,
                                    lyricsState = lyricsState,
                                    positionMsFlow = positionMsFlow,
                                    lyricOffsetMs = lyricOffsetMs,
                                    showTranslation = showTranslation,
                                    showRomanization = showRomanization,
                                    motionQuality = motionQuality,
                                    lyricFontScale = lyricFontScale,
                                    onSeekTo = onSeekTo,
                                    onToggleLike = onToggleLike,
                                    onOpenMore = { onOpenMoreSheet(song) },
                                    onOpenQuality = onOpenQualitySheet,
                                    onExpandFullLyrics = { mode = FullPlayerPageMode.LYRICS },
                                    onOpenCoverPreview = { showCoverPreview = true },
                                    onNavigateArtist = {
                                        song.artists.firstOrNull()?.mid?.let { mid ->
                                            onDismiss()
                                            onNavigateArtist(mid)
                                        }
                                    },
                                )
                            }
                        }

                        FullPlayerPageMode.LYRICS -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                BorderlessCompactSongHeader(
                                    song = song,
                                    isLiked = isLiked,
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
                                    lyricAlign = lyricAlign,
                                    lyricFontScale = lyricFontScale,
                                    onSeekTo = onSeekTo,
                                    onToggleTranslation = onToggleTranslation,
                                    onToggleRomanization = onToggleRomanization,
                                    onAdjustOffset = onAdjustLyricOffset,
                                    onResetOffset = onResetLyricOffset,
                                    onCycleAlign = onCycleLyricAlign,
                                    onCycleFontScale = onCycleLyricFontScale,
                                    onRetry = onRetryLyrics,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        FullPlayerPageMode.QUEUE -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                BorderlessCompactSongHeader(
                                    song = song,
                                    isLiked = isLiked,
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

                // Pure Borderless Floating Transport Controls (zero heavy outer box!)
                if (mode != FullPlayerPageMode.QUEUE) {
                    BorderlessTransportDeck(
                        playback = playback,
                        positionMsFlow = positionMsFlow,
                        activeMode = mode,
                        hazeState = playerHazeState,
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onCycleRepeat = onCycleRepeat,
                        onToggleLyrics = {
                            mode = if (mode == FullPlayerPageMode.LYRICS) FullPlayerPageMode.ARTWORK else FullPlayerPageMode.LYRICS
                        },
                        onOpenAudioFx = onOpenAudioFxSheet,
                        onOpenComments = onOpenCommentsSheet,
                        onToggleQueue = {
                            mode = if (mode == FullPlayerPageMode.QUEUE) FullPlayerPageMode.ARTWORK else FullPlayerPageMode.QUEUE
                        },
                    )
                } else {
                    BorderlessBottomActionRow(
                        activeMode = mode,
                        hasSleepTimer = playback.sleepRemainingMs != null,
                        speed = playback.speed,
                        onToggleLyrics = { mode = FullPlayerPageMode.LYRICS },
                        onOpenAudioFx = onOpenAudioFxSheet,
                        onOpenComments = onOpenCommentsSheet,
                        onToggleQueue = { mode = FullPlayerPageMode.ARTWORK },
                    )
                }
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

// =========================================================================
// STYLE A: Ultra-Clean Apple Music Aurora Floating Cover (zero borders!)
// =========================================================================
@Composable
private fun AuroraMinimalCoverStage(
    song: Song,
    queue: List<Song>,
    queueIndex: Int,
    isPlaying: Boolean,
    isLiked: Boolean,
    qualityLabel: String,
    atmosphere: ArtworkAtmosphere,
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
        targetValue = if (isPlaying) 1.0f else 0.85f,
        animationSpec = OnduneSprings.CoverLift,
        label = "coverLift",
    )
    val coverShadow by animateDpAsState(targetValue = if (isPlaying) 32.dp else 10.dp, label = "coverShadow")

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 32.dp),
            pageSpacing = 22.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { page ->
            val pageSong = queue.getOrNull(page) ?: song
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
            val absOff = abs(pageOffset)
            val depthScale = (1f - absOff * 0.14f) * (if (page == pagerState.currentPage) coverScale else 0.88f)
            val depthAlpha = 1f - absOff * 0.45f

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                OnduneArtwork(
                    url = pageSong.coverUrl,
                    contentDescription = pageSong.title,
                    shape = RoundedCornerShape(22.dp),
                    borderWidth = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .graphicsLayer {
                            scaleX = depthScale
                            scaleY = depthScale
                            alpha = depthAlpha
                            rotationY = pageOffset * -10f
                            cameraDistance = 14f * density
                        }
                        .shadow(
                            elevation = if (page == pagerState.currentPage) coverShadow else 8.dp,
                            shape = RoundedCornerShape(22.dp),
                            ambientColor = atmosphere.accent.copy(alpha = 0.7f),
                            spotColor = Color.Black.copy(alpha = 0.7f),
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

        BorderlessSongInfoRow(
            song = song,
            isLiked = isLiked,
            qualityLabel = qualityLabel,
            onToggleLike = onToggleLike,
            onOpenMore = onOpenMore,
            onOpenQuality = onOpenQuality,
            onNavigateArtist = onNavigateArtist,
        )

        Spacer(Modifier.height(6.dp))

        BorderlessLiveLyricLine(
            lyricsState = lyricsState,
            positionMsFlow = positionMsFlow,
            lyricOffsetMs = lyricOffsetMs,
            onClick = onOpenLyrics,
        )

        Spacer(Modifier.height(8.dp))
    }
}

// =========================================================================
// STYLE B: Salt Player Sculpted Vinyl Turntable + Mechanical Tonearm
// =========================================================================
@Composable
private fun VinylTurntableStage(
    song: Song,
    isPlaying: Boolean,
    isLiked: Boolean,
    qualityLabel: String,
    atmosphere: ArtworkAtmosphere,
    lyricsState: LyricsUiState,
    positionMsFlow: StateFlow<Long>,
    lyricOffsetMs: Long,
    onToggleLike: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenCoverPreview: () -> Unit,
    onNavigateArtist: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var vinylDegrees by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(lifecycleOwner, isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNs = 0L
            while (isActive) {
                val now = withFrameNanos { it }
                if (lastNs != 0L) {
                    val dt = ((now - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
                    vinylDegrees = (vinylDegrees + dt * 22f) % 360f
                }
                lastNs = now
            }
        }
    }

    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying) 4f else -28f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 170f),
        label = "tonearmDrop",
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .aspectRatio(1f)
                    .background(
                        Brush.radialGradient(listOf(atmosphere.accent.copy(alpha = 0.30f), Color.Transparent)),
                        shape = CircleShape,
                    )
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .aspectRatio(1f)
                    .graphicsLayer { rotationZ = vinylDegrees }
                    .pointerInput(song.mid) {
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
                            listOf(Color(0xFF0E1016), Color(0xFF282D3B), Color(0xFF0A0C11), Color(0xFF343A4C), Color(0xFF0E1016))
                        ),
                        radius = r,
                    )
                    listOf(0.92f, 0.87f, 0.82f, 0.77f, 0.72f, 0.67f).forEach { frac ->
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = r * frac,
                            style = Stroke(width = 0.8.dp.toPx()),
                        )
                    }
                }

                OnduneArtwork(
                    url = song.coverUrl,
                    contentDescription = song.title,
                    shape = CircleShape,
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth(0.62f).aspectRatio(1f),
                )

                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF14161F))
                        .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                )
            }

            // Articulated Mechanical Tonearm
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(width = 120.dp, height = 180.dp)
            ) {
                val pivot = Offset(size.width * 0.74f, size.height * 0.14f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFE5E9F0), Color(0xFF7B8396), Color(0xFF2E3340)),
                        center = pivot,
                        radius = 18.dp.toPx(),
                    ),
                    radius = 15.dp.toPx(),
                    center = pivot,
                )
                rotate(degrees = tonearmAngle, pivot = pivot) {
                    val elbow = Offset(pivot.x - 16.dp.toPx(), pivot.y + 84.dp.toPx())
                    val head = Offset(elbow.x - 24.dp.toPx(), elbow.y + 34.dp.toPx())
                    drawLine(
                        color = Color.Black.copy(alpha = 0.30f),
                        start = pivot + Offset(3f, 5f),
                        end = elbow + Offset(3f, 5f),
                        strokeWidth = 5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        brush = Brush.linearGradient(listOf(Color(0xFFF3F6FA), Color(0xFFB4BDCB)), start = pivot, end = elbow),
                        start = pivot,
                        end = elbow,
                        strokeWidth = 4.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = Color(0xFFDDE3EC),
                        start = elbow,
                        end = head,
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawRoundRect(
                        color = Color(0xFF1E222E),
                        topLeft = Offset(head.x - 8.dp.toPx(), head.y - 6.dp.toPx()),
                        size = Size(16.dp.toPx(), 24.dp.toPx()),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                }
                drawCircle(color = Color(0xFFF6F8FC), radius = 4.5.dp.toPx(), center = pivot)
            }
        }

        BorderlessSongInfoRow(
            song = song,
            isLiked = isLiked,
            qualityLabel = qualityLabel,
            onToggleLike = onToggleLike,
            onOpenMore = onOpenMore,
            onOpenQuality = onOpenQuality,
            onNavigateArtist = onNavigateArtist,
        )

        Spacer(Modifier.height(6.dp))

        BorderlessLiveLyricLine(
            lyricsState = lyricsState,
            positionMsFlow = positionMsFlow,
            lyricOffsetMs = lyricOffsetMs,
            onClick = onOpenLyrics,
        )

        Spacer(Modifier.height(8.dp))
    }
}

// =========================================================================
// STYLE C: TRUE Unobstructed Full-Bleed Editorial Poster Stage
// =========================================================================
@Composable
private fun TrueFullBleedPosterStage(
    song: Song,
    isLiked: Boolean,
    qualityLabel: String,
    lyricsState: LyricsUiState,
    positionMsFlow: StateFlow<Long>,
    lyricOffsetMs: Long,
    onToggleLike: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenCoverPreview: () -> Unit,
    onNavigateArtist: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(song.mid) {
                detectTapGestures(
                    onTap = { onOpenLyrics() },
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenCoverPreview()
                    },
                )
            },
        verticalArrangement = Arrangement.Bottom,
    ) {
        // Leave the entire upper & center poster completely open and unobstructed!
        Spacer(Modifier.weight(1f))

        BorderlessLiveLyricLine(
            lyricsState = lyricsState,
            positionMsFlow = positionMsFlow,
            lyricOffsetMs = lyricOffsetMs,
            onClick = onOpenLyrics,
            emphasized = true,
        )

        Spacer(Modifier.height(10.dp))

        BorderlessSongInfoRow(
            song = song,
            isLiked = isLiked,
            qualityLabel = qualityLabel,
            onToggleLike = onToggleLike,
            onOpenMore = onOpenMore,
            onOpenQuality = onOpenQuality,
            onNavigateArtist = onNavigateArtist,
        )

        Spacer(Modifier.height(10.dp))
    }
}

// =========================================================================
// STYLE D: TRUE 50/50 Split Cover + Centered 120fps Synced Lyrics Stage!
// Clearly showcases a prominent ~190dp floating cover on top + live scrolling lyrics below!
// =========================================================================
@Composable
private fun TrueSplitCoverAndLyricStage(
    song: Song,
    isPlaying: Boolean,
    playbackSpeed: Float,
    isLiked: Boolean,
    qualityLabel: String,
    atmosphere: ArtworkAtmosphere,
    lyricsState: LyricsUiState,
    positionMsFlow: StateFlow<Long>,
    lyricOffsetMs: Long,
    showTranslation: Boolean,
    showRomanization: Boolean,
    motionQuality: MotionQuality,
    lyricFontScale: LyricFontScale,
    onSeekTo: (Long) -> Unit,
    onToggleLike: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenQuality: () -> Unit,
    onExpandFullLyrics: () -> Unit,
    onOpenCoverPreview: () -> Unit,
    onNavigateArtist: () -> Unit,
) {
    val coverScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.90f,
        animationSpec = OnduneSprings.CoverLift,
        label = "splitCoverScale",
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(6.dp))

        // Top Half: Prominent Centered Floating Cover Art + Editorial Title
        OnduneArtwork(
            url = song.coverUrl,
            contentDescription = song.title,
            shape = RoundedCornerShape(22.dp),
            borderWidth = 0.dp,
            modifier = Modifier
                .size(196.dp)
                .graphicsLayer {
                    scaleX = coverScale
                    scaleY = coverScale
                }
                .shadow(
                    elevation = if (isPlaying) 26.dp else 10.dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = atmosphere.accent.copy(alpha = 0.65f),
                    spotColor = Color.Black.copy(alpha = 0.65f),
                )
                .applePressable(pressedScale = 0.95f, onClick = onOpenCoverPreview),
        )

        Spacer(Modifier.height(14.dp))

        BorderlessSongInfoRow(
            song = song,
            isLiked = isLiked,
            qualityLabel = qualityLabel,
            onToggleLike = onToggleLike,
            onOpenMore = onOpenMore,
            onOpenQuality = onOpenQuality,
            onNavigateArtist = onNavigateArtist,
        )

        Spacer(Modifier.height(6.dp))

        // Bottom Half: Dedicated 3-4 Line Live 120fps Synced Lyrics Window
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AppleLyricsView(
                lyricsState = lyricsState,
                positionMsFlow = positionMsFlow,
                isPlaying = isPlaying,
                playbackSpeed = playbackSpeed,
                lyricOffsetMs = lyricOffsetMs,
                showTranslation = showTranslation,
                showRomanization = showRomanization,
                motionQuality = motionQuality,
                lyricAlign = LyricAlignMode.CENTER,
                lyricFontScale = lyricFontScale,
                compactEmbedded = true,
                onSeekTo = onSeekTo,
                modifier = Modifier.fillMaxSize(),
            )
            Text(
                text = "全屏词 ↗",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.56f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 4.dp)
                    .applePressable(pressedScale = 0.92f, onClick = onExpandFullLyrics),
            )
        }
    }
}

// =========================================================================
// Ultra-Clean Borderless Song Info, Live Lyric Line & Floating Transport Deck
// =========================================================================
@Composable
private fun BorderlessSongInfoRow(
    song: Song,
    isLiked: Boolean,
    qualityLabel: String,
    onToggleLike: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenQuality: () -> Unit,
    onNavigateArtist: () -> Unit,
) {
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.18f else 1.0f,
        animationSpec = OnduneSprings.Bouncy,
        label = "heartBounce",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp),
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
            Spacer(Modifier.height(3.dp))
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
                Text(
                    text = qualityLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .applePressable(pressedScale = 0.90f, onClick = onOpenQuality)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .applePressable(pressedScale = 0.82f, onClick = onToggleLike),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isLiked) "取消喜欢" else "喜欢",
                tint = if (isLiked) Color(0xFFFF4D6D) else Color.White.copy(alpha = 0.88f),
                modifier = Modifier
                    .size(23.dp)
                    .graphicsLayer {
                        scaleX = heartScale
                        scaleY = heartScale
                    },
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .applePressable(pressedScale = 0.84f, onClick = onOpenMore),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.MoreHoriz, contentDescription = "更多", tint = Color.White.copy(alpha = 0.86f), modifier = Modifier.size(23.dp))
        }
    }
}

@Composable
private fun BorderlessLiveLyricLine(
    lyricsState: LyricsUiState,
    positionMsFlow: StateFlow<Long>,
    lyricOffsetMs: Long,
    onClick: () -> Unit,
    emphasized: Boolean = false,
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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp)
            .applePressable(pressedScale = 0.98f, onClick = onClick),
        contentAlignment = if (emphasized) Alignment.CenterStart else Alignment.Center,
    ) {
        AnimatedContent(
            targetState = currentText ?: if (lyricsState.loading) "正在同步歌词…" else "轻点查看逐字歌词",
            transitionSpec = {
                (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 }) togetherWith
                    (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 })
            },
            label = "liveLyricLine",
        ) { text ->
            Text(
                text = text,
                style = if (emphasized) {
                    MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                },
                color = Color.White.copy(alpha = if (emphasized) 0.94f else 0.72f),
                maxLines = if (emphasized) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (emphasized) TextAlign.Start else TextAlign.Center,
            )
        }
    }
}

@Composable
private fun BorderlessTransportDeck(
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    activeMode: FullPlayerPageMode,
    hazeState: HazeState,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLyrics: () -> Unit,
    onOpenAudioFx: () -> Unit,
    onOpenComments: () -> Unit,
    onToggleQueue: () -> Unit,
) {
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
            .padding(horizontal = 24.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            visible = scrubPreviewFraction != null,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.85f),
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(14.dp),
                hazeState = hazeState,
                darkGlass = true,
                borderWidth = 0.6.dp,
                modifier = Modifier.padding(bottom = 4.dp),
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
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = if (scrubPreviewFraction != null) 0.96f else 0.62f),
            )
            Text(
                text = "-${formatDurationMs(remainMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = if (scrubPreviewFraction != null) 0.96f else 0.62f),
            )
        }

        playback.error?.let { err ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = err.kind.toFriendlyMessage(err.detail),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFF8A9B),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(10.dp))

        // Clean Apple Music–style Borderless Floating Transport Icons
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
                    tint = if (playback.shuffle) Color.White else Color.White.copy(alpha = 0.44f),
                    modifier = Modifier.size(21.dp),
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

            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .applePressable(pressedScale = 0.85f, onClick = onTogglePlayPause),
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
                        label = "playIcon",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "暂停" else "播放",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp),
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
                    tint = if (playback.repeatMode == RepeatMode.OFF) Color.White.copy(alpha = 0.44f) else Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        BorderlessBottomActionRow(
            activeMode = activeMode,
            hasSleepTimer = playback.sleepRemainingMs != null,
            speed = playback.speed,
            onToggleLyrics = onToggleLyrics,
            onOpenAudioFx = onOpenAudioFx,
            onOpenComments = onOpenComments,
            onToggleQueue = onToggleQueue,
        )
    }
}

@Composable
private fun BorderlessBottomActionRow(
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
            .padding(horizontal = 16.dp, vertical = 6.dp),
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
private fun MinimalModeTabs(
    mode: FullPlayerPageMode,
    onSelectMode: (FullPlayerPageMode) -> Unit,
) {
    val entries = listOf(
        FullPlayerPageMode.ARTWORK to "播放",
        FullPlayerPageMode.LYRICS to "歌词",
        FullPlayerPageMode.QUEUE to "队列",
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        entries.forEach { (itemMode, label) ->
            val active = itemMode == mode
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .applePressable(pressedScale = 0.90f) { onSelectMode(itemMode) }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp,
                    ),
                    color = if (active) Color.White else Color.White.copy(alpha = 0.56f),
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(width = if (active) 14.dp else 4.dp, height = 2.5.dp)
                        .clip(CircleShape)
                        .background(if (active) Color.White else Color.Transparent)
                )
            }
        }
    }
}

@Composable
private fun BorderlessCompactSongHeader(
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
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OnduneArtwork(
            url = song.coverUrl,
            contentDescription = song.title,
            shape = RoundedCornerShape(12.dp),
            borderWidth = 0.dp,
            modifier = Modifier
                .size(48.dp)
                .shadow(8.dp, RoundedCornerShape(12.dp))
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
                .padding(horizontal = 24.dp, vertical = 8.dp),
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
            color = Color.White.copy(alpha = 0.64f),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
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
                            shape = RoundedCornerShape(10.dp),
                            borderWidth = 0.dp,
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
                            color = Color.White.copy(alpha = 0.66f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (index > 0) {
                        Box(
                            modifier = Modifier.size(30.dp).clip(CircleShape).applePressable { onMoveItem(index, index - 1) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "上移", tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
                        }
                    }
                    if (index < playback.queue.lastIndex) {
                        Box(
                            modifier = Modifier.size(30.dp).clip(CircleShape).applePressable { onMoveItem(index, index + 1) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "下移", tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
                        }
                    }
                    if (!isCurrent || playback.queue.size > 1) {
                        Box(
                            modifier = Modifier.size(30.dp).clip(CircleShape).applePressable { onRemoveItem(index) },
                            contentAlignment = Alignment.Center,
                        ) {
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
            .background(if (active) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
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
private fun DockIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (active) Color.White.copy(alpha = 0.20f) else Color.Transparent)
            .applePressable(pressedScale = 0.86f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color.White else Color.White.copy(alpha = 0.70f),
            modifier = Modifier.size(21.dp),
        )
    }
}
