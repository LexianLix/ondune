package app.ondune.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.ui.graphics.AnimatedEqualizerBars
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.graphics.LiquidGlassSurface
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.exponentialRubberBand
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.OnduneSprings
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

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
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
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
    val thresholdPx = with(density) { 48.dp.toPx() }
    val peakPx = with(density) { 38.dp.toPx() }
    val shape = RoundedCornerShape(24.dp)

    LiquidGlassSurface(
        shape = shape,
        hazeState = hazeState,
        accentTint = atmosphere.primary,
        blurRadius = 16.dp,
        borderWidth = 0.75.dp,
        modifier = modifier
            .height(60.dp)
            .graphicsLayer { translationX = swipeOffset.value }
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
            }
            .applePressable(pressedScale = 0.975f, onClick = onExpand),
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
                        text = song.artistLine,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .applePressable(pressedScale = 0.84f, onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    if (playback.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.textPrimary,
                        )
                    } else {
                        AnimatedContent(
                            targetState = playback.isPlaying,
                            transitionSpec = {
                                (fadeIn(tween(140)) + scaleIn(initialScale = 0.72f)) togetherWith
                                    (fadeOut(tween(110)) + scaleOut(targetScale = 0.72f))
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
