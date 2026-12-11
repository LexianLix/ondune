package app.ondune.music.ui.graphics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.OnduneSprings
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ============================================================================
// SCREENBENCH-INSPIRED ZERO-DEPENDENCY PHYSICAL MICRO-MOTION KIT FOR ONDUNE
// 1. OdometerText           (Mechanical rolling digits)
// 2. WaveformLensSlider     (AGSL refractive magnifier + Notch chapter snap + Odometer bubble)
// 3. LiquidOpticsToggle     (Refractive jelly pill switch)
// 4. HapticRotaryDial       (Thumb-rotatable physical dial with ticks & detents)
// 5. ElasticEqSlider        (Bulging tactile EQ fader with 0dB magnetic snap)
// 6. HoldToConfirmButton    (Circular/pill liquid-charge confirm button)
// 7. VoiceMatrixIndicator   (5x5 acoustic dot-matrix loader)
// 8. DynamicStatusIsland    (AI Thought Pill / Dynamic Island morphing capsule)
// 9. SwipeableTrackRow      (Spring-damped left/right swipe actions)
// ============================================================================

/**
 * 1. Mechanical Odometer Rolling Digit Text:
 * Every numeric character rolls vertically with damped spring motion when it changes,
 * while separators (':', '/', 'x') stay rock steady.
 */
@Composable
fun OdometerText(
    text: String,
    style: TextStyle = MaterialTheme.typography.labelMedium,
    color: Color = OnduneColors.current.textPrimary,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        text.forEachIndexed { idx, ch ->
            if (ch.isDigit()) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val up = targetState >= initialState
                        (slideInVertically(
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
                            initialOffsetY = { if (up) it else -it },
                        ) + fadeIn(tween(120))) togetherWith (slideOutVertically(
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 520f),
                            targetOffsetY = { if (up) -it else it },
                        ) + fadeOut(tween(100)))
                    },
                    label = "odo_$idx",
                ) { digit ->
                    Text(
                        text = digit.toString(),
                        style = style.copy(fontFeatureSettings = "tnum"),
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            } else {
                Text(
                    text = ch.toString(),
                    style = style.copy(fontFeatureSettings = "tnum"),
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * 2. Waveform Lens + Notch Chapter Scrubber Slider:
 * Upgrades OnduneWaveformSlider with:
 * - Floating AGSL Liquid Optics refractive magnifier lens on drag
 * - Floating Odometer time preview bubble following the thumb with spring damping
 * - Optional Notch chapter markers (for audiobooks/podcasts) with magnetic snap + haptic tick
 */
@Composable
fun OnduneWaveformLensSlider(
    value: Float,
    durationMs: Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onSeekCommit: (Float) -> Unit,
    onScrubPreview: (Float?) -> Unit = {},
    chapterFractions: List<Float> = emptyList(),
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.24f),
    accentColor: Color = OnduneColors.current.accent,
    formatTime: (Long) -> String,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(value) }
    var dragVelocity by remember { mutableFloatStateOf(0f) }
    var lastNotchIndex by remember { mutableIntStateOf(-1) }
    var widthPx by remember { mutableIntStateOf(1) }

    val displayValue = (if (isDragging) dragValue else value).coerceIn(0f, 1f)

    val waveAmplitude by animateFloatAsState(
        targetValue = if (isPlaying && !isBuffering && !isDragging) 4.2f else 0f,
        animationSpec = tween(380, easing = LinearEasing),
        label = "lensWaveAmp",
    )
    val strokeDp by animateDpAsState(
        targetValue = if (isDragging) 8.5.dp else 3.8.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "lensStroke",
    )
    val lensScale by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 460f),
        label = "lensOpen",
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
                    if (isBuffering) pulsePhase = (pulsePhase + dt * 0.9f) % 1f
                    else if (isPlaying) phase = (phase + dt * 4.4f) % (2f * PI.toFloat())
                }
                lastNs = now
            }
        }
    }

    fun applyNotchSnap(raw: Float): Float {
        if (chapterFractions.isEmpty()) return raw.coerceIn(0f, 1f)
        val clamped = raw.coerceIn(0f, 1f)
        val hitIdx = chapterFractions.indexOfFirst { abs(it - clamped) < 0.014f }
        if (hitIdx >= 0) {
            if (hitIdx != lastNotchIndex) {
                lastNotchIndex = hitIdx
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            return chapterFractions[hitIdx]
        }
        lastNotchIndex = -1
        return clamped
    }

    val wavePath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(chapterFractions) {
                    detectTapGestures { offset ->
                        val target = applyNotchSnap(offset.x / widthPx.toFloat())
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSeekCommit(target)
                    }
                }
                .pointerInput(chapterFractions) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragVelocity = 0f
                            dragValue = applyNotchSnap(offset.x / widthPx.toFloat())
                            onScrubPreview(dragValue)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onDragEnd = {
                            onSeekCommit(dragValue)
                            onScrubPreview(null)
                            isDragging = false
                            dragVelocity = 0f
                        },
                        onDragCancel = {
                            onScrubPreview(null)
                            isDragging = false
                            dragVelocity = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragVelocity = (dragAmount / 24f).coerceIn(-1f, 1f)
                            dragValue = applyNotchSnap(change.position.x / widthPx.toFloat())
                            onScrubPreview(dragValue)
                        },
                    )
                },
        ) {
            val cy = size.height / 2f
            val strokePx = strokeDp.toPx()
            val padX = 12.dp.toPx()
            val startX = padX
            val endX = (size.width - padX).coerceAtLeast(startX + 1f)
            val span = endX - startX
            val activeX = startX + span * displayValue

            // Inactive track
            drawLine(
                color = inactiveColor,
                start = Offset(activeX, cy),
                end = Offset(endX, cy),
                strokeWidth = strokePx * 0.78f,
                cap = StrokeCap.Round,
            )

            // Chapter notch tick dots along the track
            chapterFractions.forEach { frac ->
                val nx = startX + span * frac.coerceIn(0f, 1f)
                drawCircle(
                    color = if (frac <= displayValue) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.45f),
                    radius = 2.6.dp.toPx(),
                    center = Offset(nx, cy),
                )
            }

            if (isBuffering) {
                val shimmerCenter = startX + span * pulsePhase
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, activeColor.copy(alpha = 0.88f), Color.Transparent),
                        startX = shimmerCenter - span * 0.22f,
                        endX = shimmerCenter + span * 0.22f,
                    ),
                    start = Offset(startX, cy),
                    end = Offset(endX, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            } else if (waveAmplitude > 0.2f && activeX - startX > 6f) {
                wavePath.reset()
                val step = 4f
                val ampPx = waveAmplitude.dp.toPx() * 0.55f
                var x = startX
                wavePath.moveTo(x, cy)
                while (x <= activeX) {
                    val t = (x - startX) / span
                    val envelope = sin((x - startX) / (activeX - startX).coerceAtLeast(1f) * PI.toFloat()).coerceIn(0f, 1f)
                    val y = cy + sin(t * 28f - phase) * ampPx * (0.35f + 0.65f * envelope)
                    wavePath.lineTo(x, y)
                    x += step
                }
                drawPath(
                    path = wavePath,
                    brush = Brush.horizontalGradient(listOf(activeColor.copy(alpha = 0.72f), activeColor)),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            } else {
                drawLine(
                    brush = Brush.horizontalGradient(listOf(activeColor.copy(alpha = 0.78f), activeColor)),
                    start = Offset(startX, cy),
                    end = Offset(activeX, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }

            // Resting crystal dot thumb (fades out when refractive lens blooms)
            if (lensScale < 0.95f) {
                val restAlpha = (1f - lensScale).coerceIn(0f, 1f)
                drawCircle(
                    color = activeColor.copy(alpha = restAlpha),
                    radius = 5.4.dp.toPx(),
                    center = Offset(activeX, cy),
                )
            }
        }

        // Refractive AGSL Lens Capsule Thumb while dragging (ScreenBench Waveform Lens)
        if (lensScale > 0.02f) {
            val padPx = with(density) { 12.dp.toPx() }
            val spanPx = (widthPx - padPx * 2f).coerceAtLeast(1f)
            val thumbCenterPx = padPx + spanPx * displayValue
            val lensW = 36.dp
            val lensH = 22.dp
            val lensHalfPx = with(density) { (lensW / 2).toPx() }

            Box(
                modifier = Modifier
                    .offset { IntOffset((thumbCenterPx - lensHalfPx).roundToInt(), 0) }
                    .size(lensW, lensH)
                    .graphicsLayer {
                        scaleX = lensScale * (1f + abs(dragVelocity) * 0.22f)
                        scaleY = lensScale * (1f - abs(dragVelocity) * 0.10f)
                        alpha = lensScale
                    }
                    .liquidLensRefract(cornerRadiusDp = 11.dp, strengthPx = 7f, dispersionPx = 1.6f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.36f),
                                accentColor.copy(alpha = 0.16f),
                                Color.White.copy(alpha = 0.14f),
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.92f),
                                accentColor.copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.45f),
                            )
                        ),
                        shape = RoundedCornerShape(11.dp),
                    ),
            )

            // Floating Odometer Time Scrubber Bubble directly above finger
            val bubbleW = 72.dp
            val bubbleHalfPx = with(density) { (bubbleW / 2).toPx() }
            val bubbleX = (thumbCenterPx - bubbleHalfPx).coerceIn(0f, (widthPx - bubbleHalfPx * 2f).coerceAtLeast(0f))
            val previewMs = (displayValue * durationMs.coerceAtLeast(0L)).toLong()

            Box(
                modifier = Modifier
                    .offset { IntOffset(bubbleX.roundToInt(), with(density) { (-34).dp.roundToPx() }) }
                    .width(bubbleW)
                    .height(26.dp)
                    .graphicsLayer {
                        scaleX = 0.78f + lensScale * 0.22f
                        scaleY = 0.78f + lensScale * 0.22f
                        alpha = lensScale
                    }
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color(0xD811131B))
                    .border(0.75.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center,
            ) {
                OdometerText(
                    text = formatTime(previewMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                    ),
                    color = Color.White,
                )
            }
        }
    }
}

/**
 * 3. ScreenBench Optics Toggle:
 * Refractive liquid-glass pill switch with jelly squash-and-stretch thumb & haptic tick.
 */
@Composable
fun LiquidOpticsToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = OnduneColors.current.accent,
) {
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
        label = "opticsToggle",
    )
    val velocity = abs(progress - if (checked) 1f else 0f).coerceIn(0f, 1f)
    val trackColor by animateColorAsState(
        targetValue = if (checked) accentColor.copy(alpha = 0.88f)
        else if (palette.isDark) Color.White.copy(alpha = 0.16f)
        else Color(0xFFD9D8D2),
        animationSpec = tween(240),
        label = "opticsToggleBg",
    )

    val trackW = 54.dp
    val trackH = 31.dp
    val thumbSize = 25.dp
    val travelDp = trackW - thumbSize - 6.dp
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .size(trackW, trackH)
            .clip(RoundedCornerShape(16.dp))
            .background(trackColor)
            .border(
                width = 0.85.dp,
                color = if (checked) Color.White.copy(alpha = 0.36f) else palette.glassBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                },
            )
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset((progress * with(density) { travelDp.toPx() }).roundToInt(), 0) }
                .size(thumbSize)
                .graphicsLayer {
                    scaleX = 1f + velocity * 0.24f
                    scaleY = 1f - velocity * 0.10f
                }
                .liquidLensRefract(cornerRadiusDp = 13.dp, strengthPx = 4.5f, dispersionPx = 1f)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White, Color(0xFFF3F4F8))
                    )
                )
                .border(0.75.dp, Color.White.copy(alpha = 0.9f), CircleShape),
        )
    }
}

/**
 * 4. ScreenBench Haptic Dial / Crystal Crown:
 * One-handed horizontal thumb-rotatable ruler dial with engraved ticks, live Odometer readout,
 * crisp per-step haptic feedback, and exponential rubber-band overscroll.
 */
@Composable
fun HapticRotaryDial(
    steps: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    label: String,
    accentColor: Color = OnduneColors.current.accent,
    modifier: Modifier = Modifier,
) {
    if (steps.isEmpty()) return
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    val safeIndex = selectedIndex.coerceIn(0, steps.lastIndex)
    var dragPos by remember(steps.size) { mutableFloatStateOf(safeIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(safeIndex, isDragging) {
        if (!isDragging) dragPos = safeIndex.toFloat()
    }

    val animatedPos by animateFloatAsState(
        targetValue = dragPos,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "hapticDialPos",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(if (palette.isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.035f))
            .border(0.75.dp, palette.glassBorder, RoundedCornerShape(22.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textSecondary,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(0.75.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                OdometerText(
                    text = steps[dragPos.roundToInt().coerceIn(0, steps.lastIndex)],
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = accentColor,
                )
            }
        }

        // Tactile tick ruler strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (palette.isDark) Color(0x55000000) else Color.White.copy(alpha = 0.65f))
                .pointerInput(steps.size) {
                    val stepPx = 46.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = {
                            isDragging = false
                            val snapped = dragPos.roundToInt().coerceIn(0, steps.lastIndex)
                            dragPos = snapped.toFloat()
                            if (snapped != safeIndex) onSelectIndex(snapped)
                        },
                        onDragCancel = {
                            isDragging = false
                            dragPos = safeIndex.toFloat()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val prevSnap = dragPos.roundToInt().coerceIn(0, steps.lastIndex)
                            val raw = dragPos - dragAmount / stepPx
                            // Rubber-band beyond bounds
                            dragPos = when {
                                raw < 0f -> -exponentialRubberBand(-raw, 0.35f)
                                raw > steps.lastIndex -> steps.lastIndex + exponentialRubberBand(raw - steps.lastIndex, 0.35f)
                                else -> raw
                            }
                            val nextSnap = dragPos.roundToInt().coerceIn(0, steps.lastIndex)
                            if (nextSnap != prevSnap) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectIndex(nextSnap)
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val stepPx = 44.dp.toPx()
                val subTicks = 4
                val totalSub = steps.lastIndex * subTicks

                for (s in 0..totalSub) {
                    val unitPos = s.toFloat() / subTicks
                    val x = centerX + (unitPos - animatedPos) * stepPx
                    if (x < -12f || x > size.width + 12f) continue
                    val distRatio = (abs(x - centerX) / (size.width * 0.5f)).coerceIn(0f, 1f)
                    val fade = (1f - distRatio * distRatio).coerceIn(0.08f, 1f)
                    val isMajor = s % subTicks == 0
                    val tickH = if (isMajor) size.height * 0.52f else size.height * 0.26f
                    val tickColor = if (isMajor && abs(unitPos - animatedPos) < 0.25f) {
                        accentColor
                    } else {
                        palette.textPrimary.copy(alpha = fade * if (isMajor) 0.72f else 0.32f)
                    }
                    drawLine(
                        color = tickColor,
                        start = Offset(x, size.height * 0.5f - tickH * 0.5f),
                        end = Offset(x, size.height * 0.5f + tickH * 0.5f),
                        strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Center fixed crystal indicator needle
                drawLine(
                    color = accentColor,
                    start = Offset(centerX, 4.dp.toPx()),
                    end = Offset(centerX, size.height - 4.dp.toPx()),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        // Quick tap step pills underneath for instant jump
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            steps.forEachIndexed { idx, text ->
                val active = idx == safeIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (active) accentColor.copy(alpha = 0.18f)
                            else Color.Transparent
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dragPos = idx.toFloat()
                            onSelectIndex(idx)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (active) accentColor else palette.textTertiary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 5. ScreenBench Elastic / Bulge Vertical EQ Fader:
 * Tactile analog mixing-console fader with magnetic 0dB detent, glowing level bar, and elastic thumb swell.
 */
@Composable
fun ElasticEqFader(
    bandLabel: String,
    gainDb: Float, // -12f .. +12f
    onGainChange: (Float) -> Unit,
    accentColor: Color = OnduneColors.current.accent,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    var dragging by remember { mutableStateOf(false) }
    var snappedZero by remember { mutableStateOf(abs(gainDb) < 0.4f) }

    val bulge by animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 480f),
        label = "eqBulge",
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = if (gainDb >= 0f) "+${gainDb.roundToInt()}" else "${gainDb.roundToInt()}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (dragging) FontWeight.Bold else FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = if (dragging) accentColor else palette.textSecondary,
        )

        Canvas(
            modifier = Modifier
                .width(28.dp)
                .height(128.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            dragging = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val norm = (1f - (change.position.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                            var db = (norm * 24f) - 12f
                            if (abs(db) < 0.7f) {
                                db = 0f
                                if (!snappedZero) {
                                    snappedZero = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            } else {
                                snappedZero = false
                            }
                            onGainChange(db)
                        },
                    )
                },
        ) {
            val cx = size.width / 2f
            val padY = 10.dp.toPx()
            val topY = padY
            val botY = size.height - padY
            val midY = (topY + botY) / 2f
            val norm = ((gainDb + 12f) / 24f).coerceIn(0f, 1f)
            val thumbY = botY - norm * (botY - topY)

            // Recessed track groove (widens subtly on drag = Bulge Slider feel)
            val trackW = (4.5f + bulge * 3.5f).dp.toPx()
            drawRoundRect(
                color = if (palette.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.09f),
                topLeft = Offset(cx - trackW / 2f, topY),
                size = Size(trackW, botY - topY),
                cornerRadius = CornerRadius(trackW / 2f),
            )

            // Zero-dB center hairline tick
            drawLine(
                color = palette.textTertiary.copy(alpha = 0.45f),
                start = Offset(cx - 8.dp.toPx(), midY),
                end = Offset(cx + 8.dp.toPx(), midY),
                strokeWidth = 1.dp.toPx(),
            )

            // Active fill from 0dB center toward current gain
            val fillTop = minOf(midY, thumbY)
            val fillHeight = abs(thumbY - midY).coerceAtLeast(2f)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(accentColor, accentColor.copy(alpha = 0.65f))),
                topLeft = Offset(cx - trackW / 2f, fillTop),
                size = Size(trackW, fillHeight),
                cornerRadius = CornerRadius(trackW / 2f),
            )

            // Elastic luminous knob
            val knobR = (6.5f + bulge * 3.2f).dp.toPx()
            if (bulge > 0.05f) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.25f * bulge),
                    radius = knobR * 1.65f,
                    center = Offset(cx, thumbY),
                )
            }
            drawCircle(
                color = Color.White,
                radius = knobR,
                center = Offset(cx, thumbY),
            )
            drawCircle(
                color = accentColor,
                radius = knobR * 0.42f,
                center = Offset(cx, thumbY),
            )
        }

        Text(
            text = bandLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = palette.textTertiary,
            maxLines = 1,
        )
    }
}

/**
 * 6. ScreenBench Hold to Confirm Button:
 * Prevents accidental destructive actions (clear cache, sign out all) with a tactile
 * liquid-fill progress sweep + completion haptic pop.
 */
@Composable
fun HoldToConfirmButton(
    label: String,
    holdingLabel: String = "继续按住以确认…",
    confirmedLabel: String = "已完成",
    onConfirmed: () -> Unit,
    dangerColor: Color = Color(0xFFEF4444),
    holdDurationMs: Int = 900,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(dangerColor.copy(alpha = if (palette.isDark) 0.14f else 0.09f))
            .border(0.9.dp, dangerColor.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isHolding = true
                        done = false
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val job = scope.launch {
                            progress.animateTo(1f, tween(holdDurationMs, easing = LinearEasing))
                            if (progress.value >= 0.99f) {
                                done = true
                                isHolding = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onConfirmed()
                                delay(1100)
                                progress.animateTo(0f, tween(280))
                                done = false
                            }
                        }
                        tryAwaitRelease()
                        job.cancel()
                        isHolding = false
                        if (!done) {
                            scope.launch {
                                progress.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 420f))
                            }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        // Liquid charge fill bar
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                .background(
                    Brush.horizontalGradient(
                        listOf(dangerColor.copy(alpha = 0.55f), dangerColor.copy(alpha = 0.92f))
                    )
                ),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (done) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = when {
                    done -> confirmedLabel
                    isHolding -> holdingLabel
                    else -> label
                },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (progress.value > 0.45f || done) Color.White else dangerColor,
            )
        }
    }
}

/**
 * 7. ScreenBench Voice Matrix Loader:
 * Crisp 5x5 acoustic breathing dot matrix replacing generic Material CircularProgressIndicator.
 */
@Composable
fun VoiceMatrixIndicator(
    color: Color = OnduneColors.current.accent,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "voiceMatrix")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "voiceMatrixPhase",
    )

    Canvas(modifier = modifier.size(size)) {
        val grid = 5
        val cell = this.size.minDimension / grid
        val center = (grid - 1) / 2f
        for (r in 0 until grid) {
            for (c in 0 until grid) {
                val dist = kotlin.math.hypot((r - center).toDouble(), (c - center).toDouble()).toFloat()
                val wave = (sin(phase - dist * 1.15f) * 0.5f + 0.5f)
                val radius = cell * (0.16f + 0.22f * wave)
                drawCircle(
                    color = color.copy(alpha = 0.26f + 0.74f * wave),
                    radius = radius,
                    center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                )
            }
        }
    }
}

/**
 * 8. ScreenBench Dynamic Island + AI Thought Pill:
 * Morphing translucent status capsule for lossless fallback, AI transcript loading, or sleep countdown.
 */
@Composable
fun DynamicStatusIsland(
    text: String?,
    accentColor: Color = OnduneColors.current.accent,
    isThinking: Boolean = false,
    icon: ImageVector = Icons.Rounded.AutoAwesome,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = !text.isNullOrBlank(),
        enter = fadeIn(tween(220)) + scaleIn(spring(dampingRatio = 0.68f, stiffness = 460f), initialScale = 0.82f),
        exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.85f),
        modifier = modifier,
    ) {
        val content = text.orEmpty()
        LiquidGlassSurface(
            shape = RoundedCornerShape(999.dp),
            darkGlass = true,
            accentTint = accentColor,
            blurRadius = 18.dp,
            borderWidth = 0.85.dp,
            modifier = Modifier
                .animateContentSize(animationSpec = spring(dampingRatio = 0.72f, stiffness = 440f))
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isThinking) {
                    VoiceMatrixIndicator(color = accentColor, size = 15.dp)
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = content,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 9. ScreenBench Swipe Action Track Wrapper:
 * Damped horizontal swipe-to-reveal shortcuts:
 * - Swipe Right -> "下一首播放" (Queue Next)
 * - Swipe Left  -> "喜欢 / 取消喜欢" (Toggle Favorite)
 */
@Composable
fun SwipeableActionTrackRow(
    isLiked: Boolean,
    onPlayNext: () -> Unit,
    onToggleLike: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val offsetX = remember { Animatable(0f) }
    val triggerPx = with(density) { 68.dp.toPx() }
    val maxPx = with(density) { 88.dp.toPx() }
    var triggered by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)),
    ) {
        // Revealed liquid action background
        val px = offsetX.value
        if (abs(px) > 4f) {
            val isRight = px > 0f
            val ratio = (abs(px) / triggerPx).coerceIn(0f, 1f)
            val bg = if (isRight) Color(0xFF0EA5E9).copy(alpha = 0.22f + 0.62f * ratio)
            else Color(0xFFFF375F).copy(alpha = 0.22f + 0.62f * ratio)
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(bg)
                    .padding(horizontal = 20.dp),
                horizontalArrangement = if (isRight) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isRight) Icons.Rounded.QueueMusic
                    else if (isLiked) Icons.Rounded.FavoriteBorder else Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            val sc = 0.78f + ratio * 0.34f
                            scaleX = sc; scaleY = sc
                        },
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isRight) "下一首播放" else if (isLiked) "取消喜欢" else "加入喜欢",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offsetX.value }
                .pointerInput(isLiked) {
                    detectHorizontalDragGestures(
                        onDragStart = { triggered = false },
                        onHorizontalDrag = { change, dragAmount ->
                            // Only intercept deliberate horizontal intent
                            if (abs(dragAmount) > 1.5f || abs(offsetX.value) > 2f) {
                                change.consume()
                                val next = exponentialRubberBand(offsetX.value + dragAmount, maxPx)
                                if (abs(next) >= triggerPx && !triggered) {
                                    triggered = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (abs(next) < triggerPx * 0.85f) {
                                    triggered = false
                                }
                                scope.launch { offsetX.snapTo(next) }
                            }
                        },
                        onDragEnd = {
                            val cur = offsetX.value
                            scope.launch {
                                if (cur >= triggerPx) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPlayNext()
                                } else if (cur <= -triggerPx) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleLike()
                                }
                                offsetX.animateTo(0f, OnduneSprings.Bouncy)
                            }
                        },
                        onDragCancel = {
                            scope.launch { offsetX.animateTo(0f, OnduneSprings.Snappy) }
                        },
                    )
                },
            content = content,
        )
    }
}
