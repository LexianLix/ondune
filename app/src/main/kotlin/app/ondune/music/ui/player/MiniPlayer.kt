package app.ondune.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.ui.graphics.AnimatedEqualizerBars
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.graphics.LiquidGlassSurface
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.VoiceMatrixIndicator
import app.ondune.music.ui.graphics.exponentialRubberBand
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.OnduneSprings
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import app.ondune.music.ui.theme.formatDurationMs
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * High-craft iOS 26 Liquid Glass MiniPlayer with exponential rubber-band swipe-to-skip
 * and isolated progress-bar recomposition (zero parent recompositions!).
 */
@Composable
fun FloatingMiniPlayer(
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    atmosphere: ArtworkAtmosphere,
    hazeState: HazeState,
    isLiked: Boolean = false,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleLike: () -> Unit = {},
    onOpenAudioFx: () -> Unit = {},
    onOpenQuality: () -> Unit = {},
    onOpenCdShelf: () -> Unit = {},
    onCoverBoundsChanged: (Rect) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val song = playback.song ?: return
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val swipeOffset = remember { Animatable(0f) }
    var rawDragPx by remember { mutableFloatStateOf(0f) }
    var showFluidMenu by remember { mutableStateOf(false) }
    val thresholdPx = with(density) { 48.dp.toPx() }
    val peakPx = with(density) { 38.dp.toPx() }
    val shape = RoundedCornerShape(18.dp)

    val liveSubtitle = when {
        playback.sleepEpisodesRemaining > 0 -> "定时 · 播完 ${playback.sleepEpisodesRemaining} 集 · ${song.artistLine}"
        playback.sleepRemainingMs != null -> "定时 · ${formatDurationMs(playback.sleepRemainingMs ?: 0L)} · ${song.artistLine}"
        playback.activeFallbackSource != null -> "${playback.activeFallbackSource?.badge} · ${song.artistLine}"
        else -> song.artistLine
    }

    Box(modifier = modifier) {
        LiquidGlassSurface(
            shape = shape,
            hazeState = hazeState,
            blurRadius = 20.dp,
            borderWidth = 0.7.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.16f),
                )
                .graphicsLayer {
                    val ratio = (swipeOffset.value / peakPx.coerceAtLeast(1f)).coerceIn(-1f, 1f)
                    translationX = swipeOffset.value
                    rotationY = ratio * 8f
                    rotationZ = ratio * 1.2f
                    cameraDistance = 14f * density.density
                }
                .pointerInput(song.mid) {
                    detectTapGestures(
                        onTap = { onExpand() },
                        onLongPress = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showFluidMenu = true
                        },
                    )
                }
                .pointerInput(song.mid) {
                    detectHorizontalDragGestures(
                        onDragStart = { rawDragPx = 0f },
                        onDragEnd = {
                            val d = rawDragPx
                            rawDragPx = 0f
                            scope.launch {
                                when {
                                    d < -thresholdPx -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        swipeOffset.animateTo(-peakPx, tween(100, easing = FastOutSlowInEasing))
                                        onSkipNext()
                                        swipeOffset.animateTo(0f, OnduneSprings.Bouncy)
                                    }
                                    d > thresholdPx -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        swipeOffset.animateTo(peakPx, tween(100, easing = FastOutSlowInEasing))
                                        onSkipPrevious()
                                        swipeOffset.animateTo(0f, OnduneSprings.Bouncy)
                                    }
                                    else -> swipeOffset.animateTo(0f, OnduneSprings.Snappy)
                                }
                            }
                        },
                        onDragCancel = {
                            rawDragPx = 0f
                            scope.launch { swipeOffset.animateTo(0f, OnduneSprings.Snappy) }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            rawDragPx += dragAmount
                            scope.launch {
                                swipeOffset.snapTo(exponentialRubberBand(rawDragPx, peakPx))
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    var accumY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { accumY = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            accumY += dragAmount
                            if (accumY < -44f) {
                                accumY = 0f
                                onExpand()
                            }
                        },
                    )
                },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .onGloballyPositioned { coords ->
                                onCoverBoundsChanged(coords.boundsInRoot())
                            },
                    ) {
                        OnduneArtwork(
                            url = song.coverUrl,
                            contentDescription = song.title,
                            modifier = Modifier.size(44.dp),
                            shape = RoundedCornerShape(13.dp),
                        )
                        if (playback.isPlaying) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color.Black.copy(alpha = 0.30f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                AnimatedEqualizerBars(isPlaying = true, color = Color.White)
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                        )
                        Text(
                            text = liveSubtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (playback.activeFallbackSource != null || playback.sleepRemainingMs != null) {
                                palette.accent
                            } else {
                                palette.textSecondary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .applePressable(pressedScale = 0.84f, onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (playback.isBuffering) {
                            VoiceMatrixIndicator(
                                size = 18.dp,
                                color = palette.textPrimary,
                            )
                        } else {
                            AnimatedContent(
                                targetState = playback.isPlaying,
                                transitionSpec = {
                                    (fadeIn(tween(150)) + scaleIn(initialScale = 0.78f)) togetherWith
                                        (fadeOut(tween(110)) + scaleOut(targetScale = 0.78f))
                                },
                                label = "miniPlayIcon",
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playing) "暂停" else "播放",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .applePressable(pressedScale = 0.84f, onClick = onSkipNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "下一首",
                            tint = palette.textPrimary.copy(alpha = 0.86f),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                MiniPlayerProgressBar(
                    positionMsFlow = positionMsFlow,
                    durationMs = playback.durationMs,
                    accentStart = palette.accent,
                    accentEnd = atmosphere.accent,
                    trackColor = palette.textTertiary.copy(alpha = 0.14f),
                )
            }
        }

        // ScreenBench Fab Fluid Menu (Long-Press Radial/Arc Liquid Quick Actions)
        if (showFluidMenu) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, with(density) { (-68).dp.roundToPx() }),
                onDismissRequest = { showFluidMenu = false },
                properties = PopupProperties(focusable = true),
            ) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(999.dp),
                    darkGlass = true,
                    accentTint = atmosphere.accent,
                    blurRadius = 22.dp,
                    borderWidth = 0.9.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FluidMenuOrb(
                            icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            label = if (isLiked) "已赞" else "喜欢",
                            tint = if (isLiked) Color(0xFFFF375F) else Color.White,
                            onClick = {
                                showFluidMenu = false
                                onToggleLike()
                            },
                        )
                        FluidMenuOrb(
                            icon = Icons.Rounded.Bedtime,
                            label = "定时/EQ",
                            tint = Color(0xFFA78BFA),
                            onClick = {
                                showFluidMenu = false
                                onOpenAudioFx()
                            },
                        )
                        FluidMenuOrb(
                            icon = Icons.Rounded.GraphicEq,
                            label = "音质",
                            tint = Color(0xFF38BDF8),
                            onClick = {
                                showFluidMenu = false
                                onOpenQuality()
                            },
                        )
                        FluidMenuOrb(
                            icon = Icons.Rounded.Album,
                            label = "唱片架",
                            tint = Color(0xFFFBBF24),
                            onClick = {
                                showFluidMenu = false
                                onOpenCdShelf()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FluidMenuOrb(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.6.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
            .applePressable(pressedScale = 0.90f) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
            color = Color.White,
        )
    }
}

@Composable
private fun MiniPlayerProgressBar(
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    accentStart: Color,
    accentEnd: Color,
    trackColor: Color,
) {
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.2.dp)
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .height(2.2.dp)
                .background(Brush.horizontalGradient(listOf(accentStart, accentEnd)))
        )
    }
}
