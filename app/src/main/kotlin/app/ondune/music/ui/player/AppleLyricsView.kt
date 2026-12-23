package app.ondune.music.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.ondune.music.core.model.LyricLine
import app.ondune.music.ui.graphics.OdometerText
import app.ondune.music.ui.graphics.VoiceMatrixIndicator
import app.ondune.music.ui.state.LyricsUiState
import app.ondune.music.ui.theme.LyricAlignMode
import app.ondune.music.ui.theme.LyricFontScale
import app.ondune.music.ui.theme.MotionQuality
import app.ondune.music.ui.theme.OnduneSprings
import app.ondune.music.ui.theme.applePressable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.abs

/**
 * 120fps frame-interpolated Apple Music–style synchronized lyrics view.
 * - Uses withFrameNanos interpolation anchored to positionMsFlow (+60ms acoustic lead) so word sweep never lags vocals.
 * - Uses interactionSource.collectIsDraggedAsState() so programmatic scrolling NEVER falsely pauses auto-centering!
 * - Uses spring animateScrollBy() for silky center-aligned gliding instead of choppy LazyColumn teleport snaps.
 */
@Composable
fun AppleLyricsView(
    lyricsState: LyricsUiState,
    positionMsFlow: StateFlow<Long>,
    isPlaying: Boolean,
    playbackSpeed: Float,
    lyricOffsetMs: Long,
    showTranslation: Boolean,
    showRomanization: Boolean,
    motionQuality: MotionQuality,
    lyricAlign: LyricAlignMode = LyricAlignMode.START,
    lyricFontScale: LyricFontScale = LyricFontScale.NORMAL,
    compactEmbedded: Boolean = false,
    onSeekTo: (Long) -> Unit,
    onToggleTranslation: () -> Unit = {},
    onToggleRomanization: () -> Unit = {},
    onAdjustOffset: (Long) -> Unit = {},
    onResetOffset: () -> Unit = {},
    onCycleAlign: () -> Unit = {},
    onCycleFontScale: () -> Unit = {},
    onOpenPoster: ((Int) -> Unit)? = null,
    onRetry: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val lines = lyricsState.data?.lines.orEmpty()
    val lifecycleOwner = LocalLifecycleOwner.current

    // High-precision 60-120fps interpolated lyric clock isolated inside AppleLyricsView
    var smoothPosMs by remember(lyricsState.songMid) { mutableLongStateOf(positionMsFlow.value) }
    var anchorPosMs by remember(lyricsState.songMid) { mutableLongStateOf(positionMsFlow.value) }
    var anchorWallNs by remember(lyricsState.songMid) { mutableLongStateOf(System.nanoTime()) }

    LaunchedEffect(positionMsFlow, lyricsState.songMid) {
        positionMsFlow.collect { reported ->
            val nowNs = System.nanoTime()
            val predicted = if (isPlaying) {
                anchorPosMs + (((nowNs - anchorWallNs) / 1_000_000.0) * playbackSpeed).toLong()
            } else anchorPosMs
            // Re-anchor smoothly if drift > 55ms or paused/seeked
            if (!isPlaying || abs(reported - predicted) > 55L || reported < predicted) {
                anchorPosMs = reported
                anchorWallNs = nowNs
                smoothPosMs = reported
            }
        }
    }

    LaunchedEffect(lifecycleOwner, isPlaying, playbackSpeed, lyricsState.songMid) {
        if (!isPlaying) {
            smoothPosMs = positionMsFlow.value
            return@LaunchedEffect
        }
        anchorPosMs = positionMsFlow.value
        anchorWallNs = System.nanoTime()
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                withFrameNanos {
                    val elapsedMs = ((System.nanoTime() - anchorWallNs) / 1_000_000.0 * playbackSpeed).toLong()
                    smoothPosMs = (anchorPosMs + elapsedMs).coerceAtLeast(0L)
                }
            }
        }
    }

    // +60ms acoustic lead compensates audio pipeline output latency so gradient matches vocals precisely
    val acousticLeadMs = if (isPlaying) 60L else 0L
    val activeIndex by remember(lines, lyricOffsetMs, acousticLeadMs) {
        derivedStateOf {
            if (lines.isEmpty()) -1
            else {
                val eff = (smoothPosMs + acousticLeadMs - lyricOffsetMs).coerceAtLeast(0L)
                var lo = 0
                var hi = lines.lastIndex
                var found = -1
                while (lo <= hi) {
                    val mid = (lo + hi) ushr 1
                    if (lines[mid].startMs <= eff) {
                        found = mid
                        lo = mid + 1
                    } else {
                        hi = mid - 1
                    }
                }
                found
            }
        }
    }

    val isIntroWaiting = lines.isNotEmpty() && activeIndex < 0 && lines.first().startMs > 2_000L

    val listState = rememberLazyListState()
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var userPausedAutoScroll by remember { mutableStateOf(false) }
    var showOffsetControls by remember { mutableStateOf(false) }

    // Only real finger drags pause auto-scroll — programmatic centering NEVER triggers this!
    LaunchedEffect(isDragged) {
        if (isDragged) {
            userPausedAutoScroll = true
        } else if (userPausedAutoScroll) {
            delay(2_400L)
            userPausedAutoScroll = false
        }
    }

    val hasTranslation = remember(lines) { lines.any { !it.translation.isNullOrBlank() } }
    val hasRomanization = remember(lines) { lines.any { !it.romanization.isNullOrBlank() } }
    val unblurAll = isDragged || userPausedAutoScroll

    Column(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.10f to Color.Black,
                            0.84f to Color.Black,
                            1.0f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            val density = LocalDensity.current
            val viewportHeightPx = with(density) { maxHeight.toPx() }
            // Set top/bottom padding to ~46%/50% of the actual viewport height so even the first & last
            // lines can rest dead-center in both tall Portrait and compact Landscape viewports!
            val topPadDp = (maxHeight * 0.44f).coerceAtLeast(36.dp)
            val bottomPadDp = (maxHeight * 0.50f).coerceAtLeast(48.dp)
            val topPadPx = with(density) { topPadDp.toPx() }
            var centeredSongMid by remember { mutableStateOf<String?>(null) }

            // Exact LazyColumn centering in viewport coordinates:
            // Note: visibleItem.offset is measured from `viewportStartOffset` (= -beforeContentPadding),
            // so the true vertical center of the viewport in item-offset coordinates is:
            //   vpStart + (vpEnd - vpStart) * 0.48f
            LaunchedEffect(activeIndex, userPausedAutoScroll, lines.size, viewportHeightPx, lyricsState.songMid) {
                if (activeIndex < 0 || lines.isEmpty() || userPausedAutoScroll) return@LaunchedEffect
                val targetItem = activeIndex + if (isIntroWaiting) 1 else 0
                val totalCount = listState.layoutInfo.totalItemsCount
                if (targetItem !in 0 until totalCount) return@LaunchedEffect

                val layoutInfo = listState.layoutInfo
                val vpStart = layoutInfo.viewportStartOffset.toFloat()
                val vpEnd = layoutInfo.viewportEndOffset.toFloat()
                val vpSpan = (vpEnd - vpStart).coerceAtLeast(viewportHeightPx)
                // Place active line right at true vertical center (47% from top — ideal optical balance!)
                val targetCenterInOffsetCoords = vpStart + vpSpan * 0.47f
                val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetItem }
                val isFirstCenterForSong = centeredSongMid != lyricsState.songMid

                runCatching {
                    if (visibleItem != null) {
                        val itemCenterInOffsetCoords = visibleItem.offset + visibleItem.size / 2f
                        val delta = itemCenterInOffsetCoords - targetCenterInOffsetCoords
                        if (isFirstCenterForSong) {
                            centeredSongMid = lyricsState.songMid
                            if (abs(delta) > 2f) {
                                listState.scrollToItem(
                                    index = targetItem,
                                    scrollOffset = (visibleItem.size / 2f - (vpSpan * 0.47f - topPadPx)).toInt(),
                                )
                            }
                        } else if (abs(delta) > 3f) {
                            listState.animateScrollBy(
                                value = delta,
                                animationSpec = spring(dampingRatio = 0.88f, stiffness = 220f),
                            )
                        }
                    } else {
                        // Because topPadDp == 44% of viewportHeight, scrollOffset = 0 places the item's top at 44%
                        // (so its center lands right around 47% dead-center!).
                        if (isFirstCenterForSong) {
                            centeredSongMid = lyricsState.songMid
                            listState.scrollToItem(index = targetItem, scrollOffset = 0)
                        } else {
                            listState.animateScrollToItem(index = targetItem, scrollOffset = 0)
                        }
                    }
                }
            }

            when {
                lyricsState.loading -> {
                    VoiceMatrixIndicator(
                        color = Color.White.copy(alpha = 0.9f),
                        size = 32.dp,
                    )
                }
                lyricsState.error != null -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = lyricsState.error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                        Spacer(Modifier.height(12.dp))
                        LyricToolbarPill(label = "重新加载歌词", active = true, onClick = onRetry)
                    }
                }
                lines.isEmpty() -> {
                    Text(
                        text = "纯音乐或暂无歌词",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 28.dp,
                            end = 28.dp,
                            top = topPadDp,
                            bottom = bottomPadDp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        if (isIntroWaiting) {
                            item("intro_dots") {
                                IntroBreathingDots(
                                    progress = ((smoothPosMs + acousticLeadMs - lyricOffsetMs).toFloat() /
                                        lines.first().startMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                                )
                            }
                        }
                        itemsIndexed(
                            items = lines,
                            key = { idx, line -> "${line.startMs}_$idx" },
                        ) { index, line ->
                            val distance = if (activeIndex >= 0) abs(index - activeIndex) else index + 1
                            AppleLyricLineItem(
                                line = line,
                                isActive = index == activeIndex,
                                isPast = activeIndex >= 0 && index < activeIndex,
                                distanceFromActive = distance,
                                effectivePositionProvider = { (smoothPosMs + acousticLeadMs - lyricOffsetMs).coerceAtLeast(0L) },
                                showTranslation = showTranslation,
                                showRomanization = showRomanization,
                                enableDepthBlur = motionQuality == MotionQuality.RICH && !unblurAll,
                                lyricAlign = if (compactEmbedded) LyricAlignMode.CENTER else lyricAlign,
                                fontSizeSp = if (compactEmbedded) (lyricFontScale.sp - 4f).coerceAtLeast(19f) else lyricFontScale.sp,
                                onClick = {
                                    userPausedAutoScroll = false
                                    onSeekTo((line.startMs + lyricOffsetMs).coerceAtLeast(0L))
                                },
                            )
                        }
                    }
                }
            }
        }

        // Collapsible minimal lyric toolbar: pure floating lyrics by default, tap "Aa" to expand tools!
        if (!compactEmbedded) {
            var showTools by remember { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.End,
            ) {
                AnimatedVisibility(
                    visible = showTools && showOffsetControls,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Row(
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .applePressable(onClick = { onAdjustOffset(-200L) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "-0.2秒", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        OdometerText(
                            text = String.format(Locale.US, "%+.1fs", lyricOffsetMs / 1000f),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .applePressable(onClick = { onAdjustOffset(200L) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "+0.2秒", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        if (lyricOffsetMs != 0L) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .applePressable(onClick = onResetOffset),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "重置偏移", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasTranslation) {
                        LyricToolbarPill(label = "译", active = showTranslation, onClick = onToggleTranslation)
                    }
                    if (hasRomanization) {
                        LyricToolbarPill(label = "音", active = showRomanization, onClick = onToggleRomanization)
                    }
                    if (showTools) {
                        LyricToolbarPill(label = lyricAlign.label, active = lyricAlign == LyricAlignMode.CENTER, onClick = onCycleAlign)
                        LyricToolbarPill(label = lyricFontScale.label, active = lyricFontScale != LyricFontScale.NORMAL, onClick = onCycleFontScale)
                        LyricToolbarPill(
                            label = if (lyricOffsetMs == 0L) "微调" else String.format(Locale.US, "%+.1fs", lyricOffsetMs / 1000f),
                            active = showOffsetControls || lyricOffsetMs != 0L,
                            onClick = { showOffsetControls = !showOffsetControls },
                        )
                        if (onOpenPoster != null && lines.isNotEmpty()) {
                            LyricToolbarPill(
                                label = "海报",
                                active = false,
                                onClick = { onOpenPoster(activeIndex.coerceAtLeast(0)) },
                            )
                        }
                    }
                    LyricToolbarPill(
                        label = if (showTools) "收起" else "Aa",
                        active = showTools,
                        onClick = {
                            showTools = !showTools
                            if (!showTools) showOffsetControls = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun IntroBreathingDots(progress: Float) {
    val transition = rememberInfiniteTransition(label = "introDots")
    val pulse by transition.animateFloat(
        initialValue = 0.76f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dotPulse",
    )
    Row(
        modifier = Modifier.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { idx ->
            val lit = progress >= (idx / 3f)
            val dotAlpha = if (lit) 0.94f else 0.34f
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .graphicsLayer {
                        val s = if (lit) pulse else 0.9f
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = dotAlpha))
            )
        }
    }
}

@Composable
private fun AppleLyricLineItem(
    line: LyricLine,
    isActive: Boolean,
    isPast: Boolean,
    distanceFromActive: Int,
    effectivePositionProvider: () -> Long,
    showTranslation: Boolean,
    showRomanization: Boolean,
    enableDepthBlur: Boolean,
    lyricAlign: LyricAlignMode,
    fontSizeSp: Float,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val isCentered = lyricAlign == LyricAlignMode.CENTER
    val textAlign = if (isCentered) TextAlign.Center else TextAlign.Start
    val lineHeightSp = (fontSizeSp * 1.34f).sp
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.04f else 0.94f,
        animationSpec = OnduneSprings.CoverLift,
        label = "lyricScale",
    )
    val baseAlpha by animateFloatAsState(
        targetValue = when {
            isActive -> 1.0f
            distanceFromActive == 1 -> if (isPast) 0.38f else 0.52f
            distanceFromActive == 2 -> 0.30f
            else -> 0.18f
        },
        animationSpec = OnduneSprings.Gentle,
        label = "lyricAlpha",
    )
    val activeShadow = remember {
        Shadow(color = Color.White.copy(alpha = 0.32f), offset = Offset.Zero, blurRadius = 16f)
    }

    // Use GPU-cheap depth alpha + scale on graphicsLayer instead of per-row animated Modifier.blur()
    // so 120Hz LazyColumn scrolling never stalls RenderThread recreating RenderEffects every frame.
    val depthAlpha = if (enableDepthBlur && !isActive) {
        when (distanceFromActive) {
            1 -> baseAlpha * 0.92f
            2 -> baseAlpha * 0.80f
            else -> baseAlpha * 0.68f
        }
    } else baseAlpha

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (isActive) 1f else (depthAlpha / baseAlpha.coerceAtLeast(0.01f)).coerceIn(0.55f, 1f)
                transformOrigin = TransformOrigin(if (isCentered) 0.5f else 0f, 0.5f)
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        if (isActive && line.isWordByWord && line.words.isNotEmpty()) {
            ActiveWordByWordLine(
                line = line,
                effectivePositionProvider = effectivePositionProvider,
                activeShadow = activeShadow,
                fontSizeSp = fontSizeSp,
                textAlign = textAlign,
            )
        } else {
            Text(
                text = line.text,
                textAlign = textAlign,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = fontSizeSp.sp,
                    lineHeight = lineHeightSp,
                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    shadow = if (isActive) activeShadow else null,
                ),
                color = Color.White.copy(alpha = baseAlpha),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (showRomanization && !line.romanization.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = line.romanization.orEmpty(),
                textAlign = textAlign,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = if (isActive) 0.72f else baseAlpha * 0.72f),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (showTranslation && !line.translation.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = line.translation.orEmpty(),
                textAlign = textAlign,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = (fontSizeSp * 0.58f).coerceIn(13.5f, 18f).sp,
                    lineHeight = (fontSizeSp * 0.80f).coerceIn(19f, 25f).sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = Color.White.copy(alpha = if (isActive) 0.84f else baseAlpha * 0.76f),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ActiveWordByWordLine(
    line: LyricLine,
    effectivePositionProvider: () -> Long,
    activeShadow: Shadow,
    fontSizeSp: Float,
    textAlign: TextAlign,
) {
    val effectiveMs = effectivePositionProvider()
    val annotated = buildAnnotatedString {
        line.words.forEach { word ->
            val dur = (word.endMs - word.startMs).coerceAtLeast(1L)
            val raw = ((effectiveMs - word.startMs).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            val eased = 1f - (1f - raw) * (1f - raw) * (1f - raw)
            val wordAlpha = when {
                raw >= 1f -> 1.0f
                raw <= 0f -> 0.36f
                else -> 0.45f + 0.55f * eased
            }
            withStyle(
                SpanStyle(
                    color = Color.White.copy(alpha = wordAlpha),
                    shadow = if (raw > 0.12f) activeShadow else null,
                )
            ) {
                append(word.text)
            }
        }
    }
    Text(
        text = annotated,
        textAlign = textAlign,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.34f).sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun LyricToolbarPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val bgAlpha by animateFloatAsState(
        targetValue = if (active) 0.22f else 0.09f,
        animationSpec = tween(200),
        label = "pillBg",
    )
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = bgAlpha))
            .applePressable(pressedScale = 0.90f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
            color = if (active) Color.White else Color.White.copy(alpha = 0.72f),
        )
    }
}
