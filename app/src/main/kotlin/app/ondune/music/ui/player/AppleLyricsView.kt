package app.ondune.music.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ondune.music.core.model.LyricLine
import app.ondune.music.ui.state.LyricsUiState
import app.ondune.music.ui.theme.MotionQuality
import app.ondune.music.ui.theme.OnduneSprings
import app.ondune.music.ui.theme.applePressable
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

@Composable
fun AppleLyricsView(
    lyricsState: LyricsUiState,
    positionMs: Long,
    lyricOffsetMs: Long,
    showTranslation: Boolean,
    showRomanization: Boolean,
    motionQuality: MotionQuality,
    onSeekTo: (Long) -> Unit,
    onToggleTranslation: () -> Unit,
    onToggleRomanization: () -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = lyricsState.data?.lines.orEmpty()
    val effectiveMs = (positionMs - lyricOffsetMs).coerceAtLeast(0L)

    val activeIndex by remember(lines, effectiveMs) {
        derivedStateOf {
            if (lines.isEmpty()) -1
            else {
                var found = -1
                for (i in lines.indices) {
                    if (effectiveMs >= lines[i].startMs) {
                        found = i
                    } else break
                }
                found
            }
        }
    }

    val listState = rememberLazyListState()
    var lastManualInteractionMs by remember { mutableLongStateOf(0L) }
    var showOffsetControls by remember { mutableStateOf(false) }

    val isUserScrolling by remember {
        derivedStateOf { listState.isScrollInProgress }
    }
    LaunchedEffect(isUserScrolling) {
        if (isUserScrolling) {
            lastManualInteractionMs = System.currentTimeMillis()
        }
    }

    LaunchedEffect(activeIndex, lines.size) {
        if (activeIndex < 0 || lines.isEmpty()) return@LaunchedEffect
        val elapsedSinceManual = System.currentTimeMillis() - lastManualInteractionMs
        if (elapsedSinceManual < 3_800L) {
            delay(3_800L - elapsedSinceManual)
        }
        if (!listState.isScrollInProgress) {
            runCatching {
                listState.animateScrollToItem(
                    index = activeIndex,
                    scrollOffset = -180,
                )
            }
        }
    }

    val hasTranslation = remember(lines) { lines.any { !it.translation.isNullOrBlank() } }
    val hasRomanization = remember(lines) { lines.any { !it.romanization.isNullOrBlank() } }
    val unblurAll = isUserScrolling || (System.currentTimeMillis() - lastManualInteractionMs < 2_500L)

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    // Apple Music silky top & bottom edge feathering
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.10f to Color.Black,
                            0.86f to Color.Black,
                            1.0f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            when {
                lyricsState.loading -> {
                    CircularProgressIndicator(
                        color = Color.White.copy(alpha = 0.85f),
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(28.dp),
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
                        LyricToolbarPill(
                            label = "重新加载歌词",
                            active = true,
                            onClick = onRetry,
                        )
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
                            start = 26.dp,
                            end = 26.dp,
                            top = 120.dp,
                            bottom = 180.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        itemsIndexed(
                            items = lines,
                            key = { idx, line -> "${line.startMs}_$idx" },
                        ) { index, line ->
                            val distance = if (activeIndex >= 0) abs(index - activeIndex) else index
                            AppleLyricLineItem(
                                line = line,
                                isActive = index == activeIndex,
                                isPast = activeIndex >= 0 && index < activeIndex,
                                distanceFromActive = distance,
                                effectivePositionMs = effectiveMs,
                                showTranslation = showTranslation,
                                showRomanization = showRomanization,
                                enableDepthBlur = motionQuality == MotionQuality.RICH && !unblurAll,
                                onClick = {
                                    lastManualInteractionMs = 0L
                                    onSeekTo((line.startMs + lyricOffsetMs).coerceAtLeast(0L))
                                },
                            )
                        }
                    }
                }
            }
        }

        // Compact frosted lyric toolbar (Translation / Romanization / ±5s Offset)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(
                visible = showOffsetControls,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Row(
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .applePressable(onClick = { onAdjustOffset(-500L) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "-0.5秒", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = String.format(Locale.US, "歌词偏移 %+.1fs", lyricOffsetMs / 1000f),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .applePressable(onClick = { onAdjustOffset(500L) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "+0.5秒", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    if (lyricOffsetMs != 0L) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .applePressable(onClick = onResetOffset),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "重置偏移", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasTranslation) {
                    LyricToolbarPill(label = "译", active = showTranslation, onClick = onToggleTranslation)
                }
                if (hasRomanization) {
                    LyricToolbarPill(label = "音", active = showRomanization, onClick = onToggleRomanization)
                }
                LyricToolbarPill(
                    label = if (lyricOffsetMs == 0L) "微调" else String.format(Locale.US, "%+.1fs", lyricOffsetMs / 1000f),
                    active = showOffsetControls || lyricOffsetMs != 0L,
                    onClick = { showOffsetControls = !showOffsetControls },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppleLyricLineItem(
    line: LyricLine,
    isActive: Boolean,
    isPast: Boolean,
    distanceFromActive: Int,
    effectivePositionMs: Long,
    showTranslation: Boolean,
    showRomanization: Boolean,
    enableDepthBlur: Boolean,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.03f else 0.94f,
        animationSpec = OnduneSprings.CoverLift,
        label = "lyricScale",
    )
    val baseAlpha by animateFloatAsState(
        targetValue = when {
            isActive -> 1.0f
            distanceFromActive == 1 -> if (isPast) 0.36f else 0.50f
            distanceFromActive == 2 -> 0.30f
            else -> 0.20f
        },
        animationSpec = OnduneSprings.Gentle,
        label = "lyricAlpha",
    )
    val blurRadius by animateDpAsState(
        targetValue = when {
            !enableDepthBlur || isActive -> 0.dp
            distanceFromActive == 1 -> 1.2.dp
            distanceFromActive == 2 -> 2.4.dp
            else -> 3.6.dp
        },
        label = "lyricBlur",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(vertical = 4.dp),
    ) {
        if (isActive && line.isWordByWord && line.words.isNotEmpty()) {
            // Apple Music word-by-word luminous fill + gentle vertical lift
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                line.words.forEach { word ->
                    val duration = (word.endMs - word.startMs).coerceAtLeast(1L)
                    val progress = ((effectivePositionMs - word.startMs).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    val isSinging = progress > 0f && progress < 1f
                    val wordAlpha = when {
                        progress >= 1f -> 1f
                        progress > 0f -> 0.48f + 0.52f * progress
                        else -> 0.38f
                    }
                    val liftY = if (isSinging) -2.4f * kotlin.math.sin(progress * Math.PI).toFloat() else 0f
                    Text(
                        text = word.text,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 27.sp,
                            lineHeight = 35.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                        ),
                        color = Color.White.copy(alpha = wordAlpha),
                        modifier = Modifier.graphicsLayer {
                            translationY = liftY * density
                        },
                    )
                }
            }
        } else {
            Text(
                text = line.text,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 27.sp,
                    lineHeight = 35.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                ),
                color = Color.White.copy(alpha = baseAlpha),
            )
        }

        if (showRomanization && !line.romanization.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = line.romanization.orEmpty(),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = Color.White.copy(alpha = if (isActive) 0.68f else baseAlpha * 0.72f),
            )
        }

        if (showTranslation && !line.translation.isNullOrBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = line.translation.orEmpty(),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = Color.White.copy(alpha = if (isActive) 0.80f else baseAlpha * 0.78f),
            )
        }
    }
}

@Composable
private fun LyricToolbarPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.10f))
            .border(0.5.dp, Color.White.copy(alpha = if (active) 0.42f else 0.16f), RoundedCornerShape(16.dp))
            .applePressable(pressedScale = 0.92f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) Color.White else Color.White.copy(alpha = 0.72f),
        )
    }
}
