package app.ondune.music.ui.graphics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

/**
 * Exponential-resistance rubber-band curve inspired by NeriPlayer's MiniPlayer swipe physics.
 */
fun exponentialRubberBand(distancePx: Float, peakPx: Float): Float {
    if (distancePx == 0f || peakPx <= 0f) return 0f
    return sign(distancePx) * peakPx * (1f - exp(-abs(distancePx) / peakPx))
}

/**
 * Smooth staggered spring entrance for cards, shelves, and headers.
 */
@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceIn(0, 8) * 42L))
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "staggerAlpha",
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 28f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "staggerY",
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.965f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "staggerScale",
    )
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            translationY = offsetY * density
            scaleX = scale
            scaleY = scale
        }
    ) {
        content()
    }
}

/**
 * Living animated sine-wave playback progress slider inspired by NeriPlayer's WaveformSlider
 * fused with Apple Music's tactile drag-to-thicken scrub feel.
 */
@Composable
fun OnduneWaveformSlider(
    value: Float,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onSeekCommit: (Float) -> Unit,
    onScrubPreview: (Float?) -> Unit = {},
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.24f),
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isDragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(value) }
    var widthPx by remember { mutableIntStateOf(1) }

    val displayValue = (if (isDragging) dragValue else value).coerceIn(0f, 1f)

    // Smoothly morphs from living sine wave when playing -> flat thick bar when paused/dragging
    val waveAmplitude by animateFloatAsState(
        targetValue = if (isPlaying && !isBuffering && !isDragging) 4.2f else 0f,
        animationSpec = tween(420, easing = LinearEasing),
        label = "waveAmp",
    )
    val strokeDp by animateDpAsState(
        targetValue = if (isDragging) 8.dp else 3.8.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
        label = "waveStroke",
    )
    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isDragging) 8.5.dp else 5.2.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "waveThumb",
    )

    var phase by remember { mutableFloatStateOf(0f) }
    var pulsePhase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(lifecycleOwner, isPlaying, isBuffering, isDragging) {
        if ((!isPlaying && !isBuffering) || isDragging) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNs = 0L
            while (isActive) {
                val now = withFrameNanos { it }
                if (lastNs != 0L) {
                    val dt = ((now - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
                    if (isBuffering) {
                        pulsePhase = (pulsePhase + dt * 0.9f) % 1f
                    } else if (isPlaying) {
                        phase = (phase + dt * 4.4f) % (2f * PI.toFloat())
                    }
                }
                lastNs = now
            }
        }
    }

    val wavePath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val target = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeekCommit(target)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragValue = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        onScrubPreview(dragValue)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    onDragEnd = {
                        onSeekCommit(dragValue)
                        onScrubPreview(null)
                        isDragging = false
                    },
                    onDragCancel = {
                        onScrubPreview(null)
                        isDragging = false
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragValue = (change.position.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        onScrubPreview(dragValue)
                    },
                )
            }
    ) {
        val cy = size.height / 2f
        val thumbR = thumbRadiusDp.toPx()
        val strokePx = strokeDp.toPx()
        val startX = thumbR
        val endX = (size.width - thumbR).coerceAtLeast(startX + 1f)
        val span = endX - startX
        val activeX = startX + span * displayValue

        // Inactive track
        drawLine(
            color = inactiveColor,
            start = Offset(activeX, cy),
            end = Offset(endX, cy),
            strokeWidth = strokePx * 0.82f,
            cap = StrokeCap.Round,
        )

        // Buffering shimmer wave
        if (isBuffering) {
            val shimmerCenter = startX + span * pulsePhase
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, activeColor.copy(alpha = 0.85f), Color.Transparent),
                    startX = shimmerCenter - span * 0.22f,
                    endX = shimmerCenter + span * 0.22f,
                ),
                start = Offset(startX, cy),
                end = Offset(endX, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }

        // Active wavy or flat played segment
        val playedLen = (activeX - startX).coerceAtLeast(0f)
        if (playedLen > 1f) {
            if (waveAmplitude > 0.15f) {
                wavePath.reset()
                val ampPx = waveAmplitude * density
                val steps = (playedLen / 5f).toInt().coerceIn(24, 150)
                val frequency = 0.055f / density
                for (i in 0..steps) {
                    val t = i.toFloat() / steps.toFloat()
                    val x = startX + playedLen * t
                    // Taper smoothly near both endpoints for seamless visual polish
                    val envelope = sin(t * PI).toFloat().coerceIn(0f, 1f)
                    val smoothEnv = envelope * envelope.coerceAtMost(1f)
                    val y = cy + sin((x - startX) * frequency - phase) * ampPx * smoothEnv
                    if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                }
                drawPath(
                    path = wavePath,
                    color = activeColor,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            } else {
                drawLine(
                    color = activeColor,
                    start = Offset(startX, cy),
                    end = Offset(activeX, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Soft glow halo around thumb while scrubbing
        if (isDragging) {
            drawCircle(
                color = activeColor.copy(alpha = 0.26f),
                radius = thumbR * 1.9f,
                center = Offset(activeX, cy),
            )
        }
        drawCircle(
            color = activeColor,
            radius = thumbR,
            center = Offset(activeX, cy),
        )
    }
}

/**
 * Circular ripple theme-switch reveal overlay inspired by NeriPlayer's ThemeRevealOverlay.
 */
@Composable
fun ThemeRevealOverlay(
    origin: Offset,
    previousBgColor: Color,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = tween(560, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(color = previousBgColor)
            val maxR = listOf(
                hypot(origin.x, origin.y),
                hypot(size.width - origin.x, origin.y),
                hypot(origin.x, size.height - origin.y),
                hypot(size.width - origin.x, size.height - origin.y),
            ).maxOrNull() ?: size.maxDimension
            val currentR = (1f + (maxR - 1f) * progress.value).coerceAtLeast(1f)
            val haloAlpha = (1f - progress.value) * 0.22f
            if (haloAlpha > 0.005f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = haloAlpha), Color.Transparent),
                        center = origin,
                        radius = currentR * 1.18f,
                    ),
                    radius = currentR * 1.18f,
                    center = origin,
                )
            }
            drawCircle(
                color = Color.Transparent,
                radius = currentR,
                center = origin,
                blendMode = BlendMode.Clear,
            )
        }
    }
}

/**
 * Full-screen pinch-to-zoom cover art preview dialog inspired by NeriPlayer.
 */
@Composable
fun CoverArtworkPreviewDialog(
    coverUrl: String?,
    title: String,
    onDismiss: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val enterScale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "previewEnter",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.88f))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onDismiss() },
                        onDoubleTap = {
                            scale = if (scale > 1.2f) 1f else 2.2f
                            if (scale == 1f) offset = Offset.Zero
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                        scale = nextScale
                        offset = if (nextScale > 1.02f) offset + pan else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            OnduneArtwork(
                url = coverUrl,
                contentDescription = title,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .padding(24.dp)
                    .size(340.dp)
                    .graphicsLayer {
                        val s = scale * enterScale
                        scaleX = s
                        scaleY = s
                        translationX = offset.x
                        translationY = offset.y
                    }
                    .shadow(36.dp, RoundedCornerShape(22.dp)),
            )
        }
    }
}
