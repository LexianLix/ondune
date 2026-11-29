package app.ondune.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.OnduneSprings
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun FloatingMiniPlayer(
    playback: PlaybackState,
    positionMs: Long,
    atmosphere: ArtworkAtmosphere,
    hazeState: HazeState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = playback.song ?: return
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dragOffsetX = remember { Animatable(0f) }

    val progress = if (playback.durationMs > 0L) {
        (positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val shape = RoundedCornerShape(18.dp)
    val glassStyle = if (palette.isDark) HazeMaterials.thin(palette.glassSurface) else HazeMaterials.ultraThin(palette.glassSurface)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .offset { IntOffset(dragOffsetX.value.roundToInt(), 0) }
            .shadow(
                elevation = 18.dp,
                shape = shape,
                ambientColor = atmosphere.primary.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.5f),
            )
            .clip(shape)
            .hazeEffect(state = hazeState, style = glassStyle)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        atmosphere.primary.copy(alpha = if (palette.isDark) 0.24f else 0.14f),
                        palette.glassSurface.copy(alpha = if (palette.isDark) 0.72f else 0.82f),
                        atmosphere.secondary.copy(alpha = if (palette.isDark) 0.22f else 0.10f),
                    )
                )
            )
            .border(0.75.dp, palette.glassBorder, shape)
            .pointerInput(song.mid) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val delta = dragOffsetX.value
                        scope.launch {
                            if (delta < -90f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSkipNext()
                            } else if (delta > 90f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSkipPrevious()
                            }
                            dragOffsetX.animateTo(0f, OnduneSprings.Bouncy)
                        }
                    },
                    onDragCancel = {
                        scope.launch { dragOffsetX.animateTo(0f, OnduneSprings.Snappy) }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        scope.launch {
                            val next = (dragOffsetX.value + dragAmount * 0.55f).coerceIn(-140f, 140f)
                            dragOffsetX.snapTo(next)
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
                        if (accumY < -55f) {
                            accumY = 0f
                            onExpand()
                        }
                    },
                )
            }
            .applePressable(pressedScale = 0.98f, onClick = onExpand),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OnduneArtwork(
                    url = song.coverUrl,
                    contentDescription = song.title,
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(6.dp, RoundedCornerShape(10.dp)),
                    shape = RoundedCornerShape(10.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    )
                    Text(
                        text = song.artistLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .applePressable(pressedScale = 0.86f, onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (playback.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = palette.textPrimary,
                            )
                        } else {
                            AnimatedContent(
                                targetState = playback.isPlaying,
                                transitionSpec = {
                                    (fadeIn(tween(150)) + scaleIn(initialScale = 0.72f)) togetherWith
                                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.72f))
                                },
                                label = "miniPlayIcon",
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playing) "暂停" else "播放",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .applePressable(pressedScale = 0.86f, onClick = onSkipNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "下一首",
                            tint = palette.textPrimary.copy(alpha = 0.88f),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
            // Subtle luminous progress hairline along bottom edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.2.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.2.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(palette.accent.copy(alpha = 0.8f), Color.White.copy(alpha = 0.92f))
                            )
                        )
                )
            }
        }
    }
}
