package app.ondune.music.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.theme.artistLine
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Teenage-Engineering / Braun-inspired Smoked Transparent Mechanical Cassette Deck
 * with Live Audio-Reactive Dual Analog VU Meters:
 * - Zero recompositions per frame: reel angle, tape spool ratio, and VU needle physics
 *   all update inside mutableFloatStateOf and are read strictly inside Canvas DrawScope!
 */
@Composable
fun TransparentCassetteDeckStage(
    song: Song,
    atmosphere: ArtworkAtmosphere,
    isPlaying: Boolean,
    qualityLabel: String,
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    audioEnergyProvider: () -> Float,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val reelAngleState = remember { mutableFloatStateOf(0f) }
    val vuLeftState = remember { mutableFloatStateOf(0f) }
    val vuRightState = remember { mutableFloatStateOf(0f) }
    var angularVel = remember { 0f }

    LaunchedEffect(isPlaying) {
        val targetVel = if (isPlaying) 68f else 0f // crisp mechanical reel RPM
        var lastNanos = 0L
        while (isPlaying || angularVel > 0.2f || vuLeftState.floatValue > 0.01f) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val accel = if (isPlaying) 4.2f else 5.0f
                    angularVel += (targetVel - angularVel) * (1f - exp(-accel * dt))
                    reelAngleState.floatValue = (reelAngleState.floatValue + angularVel * dt) % 360f

                    val rawE = if (isPlaying) audioEnergyProvider().coerceIn(0f, 1.15f) else 0f
                    // Natural spring-damped analog VU ballistic needles (fast attack, warm release)
                    val targetL = (rawE * 0.92f + if (isPlaying) 0.14f + 0.06f * sin(reelAngleState.floatValue * 0.11f) else 0f).coerceIn(0f, 1f)
                    val targetR = (rawE * 0.86f + if (isPlaying) 0.12f + 0.07f * cos(reelAngleState.floatValue * 0.14f) else 0f).coerceIn(0f, 1f)
                    val lAlpha = if (targetL > vuLeftState.floatValue) 1f - exp(-18f * dt) else 1f - exp(-6.5f * dt)
                    val rAlpha = if (targetR > vuRightState.floatValue) 1f - exp(-16f * dt) else 1f - exp(-6.0f * dt)
                    vuLeftState.floatValue += (targetL - vuLeftState.floatValue) * lAlpha
                    vuRightState.floatValue += (targetR - vuRightState.floatValue) * rAlpha
                }
                lastNanos = now
            }
        }
        angularVel = 0f
        vuLeftState.floatValue = 0f
        vuRightState.floatValue = 0f
    }

    val shellShape = RoundedCornerShape(22.dp)
    val accent = atmosphere.accent

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Smoked Transparent Polycarbonate Cassette Shell (1.58:1 classic compact cassette proportions)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.58f)
                .shadow(24.dp, shellShape, ambientColor = Color.Black.copy(alpha = 0.55f))
                .clip(shellShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xD820232C),
                            Color(0xE614161D),
                            Color(0xF00D0F15),
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.20f), shellShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlayPause()
                },
        ) {
            // Precision Cassette Mechanical Internals + Rotating Tape Reels (DrawScope only!)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val angleRad = (reelAngleState.floatValue * PI / 180.0).toFloat()
                val progress = if (durationMs > 0L) (positionMsFlow.value.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0.35f

                // Diagonal subtle acrylic glare across transparent shell
                drawRect(
                    brush = Brush.linearGradient(
                        0.0f to Color.White.copy(alpha = 0.08f),
                        0.32f to Color.Transparent,
                        0.68f to Color.White.copy(alpha = 0.04f),
                        1.0f to Color.Transparent,
                    ),
                )

                // Four machined corner micro-screws
                val screwPad = w * 0.055f
                val screwR = w * 0.015f
                val screws = listOf(
                    Offset(screwPad, screwPad),
                    Offset(w - screwPad, screwPad),
                    Offset(screwPad, h - screwPad),
                    Offset(w - screwPad, h - screwPad),
                )
                screws.forEach { c ->
                    drawCircle(Color(0xFF0A0B0F), radius = screwR * 1.45f, center = c)
                    drawCircle(Color.White.copy(alpha = 0.28f), radius = screwR, center = c, style = Stroke(width = 1.2f))
                    drawLine(
                        Color.White.copy(alpha = 0.35f),
                        Offset(c.x - screwR * 0.55f, c.y - screwR * 0.55f),
                        Offset(c.x + screwR * 0.55f, c.y + screwR * 0.55f),
                        strokeWidth = 1.2f,
                    )
                }

                // Clear central mechanical tape window housing
                val winLeft = w * 0.14f
                val winTop = h * 0.40f
                val winW = w * 0.72f
                val winH = h * 0.34f
                drawRoundRect(
                    color = Color(0xCC090B10),
                    topLeft = Offset(winLeft, winTop),
                    size = Size(winW, winH),
                    cornerRadius = CornerRadius(winH * 0.48f, winH * 0.48f),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(winLeft, winTop),
                    size = Size(winW, winH),
                    cornerRadius = CornerRadius(winH * 0.48f, winH * 0.48f),
                    style = Stroke(width = 1.2f),
                )

                // Magnetic tape packs shifting dynamically from Left spool -> Right spool with playback progress
                val leftCenter = Offset(w * 0.305f, winTop + winH * 0.5f)
                val rightCenter = Offset(w * 0.695f, winTop + winH * 0.5f)
                val hubR = winH * 0.31f
                val leftTapeR = hubR + winH * (0.28f * (1f - progress * 0.58f))
                val rightTapeR = hubR + winH * (0.14f + 0.24f * progress)

                drawCircle(Color(0xFF2B211C), radius = leftTapeR, center = leftCenter)
                drawCircle(Color(0xFF1F1713), radius = leftTapeR * 0.88f, center = leftCenter, style = Stroke(width = 1.5f))
                drawCircle(Color(0xFF2B211C), radius = rightTapeR, center = rightCenter)
                drawCircle(Color(0xFF1F1713), radius = rightTapeR * 0.88f, center = rightCenter, style = Stroke(width = 1.5f))

                // Rotating 6-tooth mechanical hubs
                drawCassetteHub(leftCenter, hubR, angleRad, accent)
                drawCassetteHub(rightCenter, hubR, angleRad * 1.08f, accent)

                // Center transparent gauge bridge with tiny measurement ticks
                val gaugeLeft = w * 0.42f
                val gaugeRight = w * 0.58f
                val gaugeY = winTop + winH * 0.5f
                drawLine(
                    color = Color.White.copy(alpha = 0.14f),
                    start = Offset(gaugeLeft, gaugeY),
                    end = Offset(gaugeRight, gaugeY),
                    strokeWidth = 1.2f,
                )
                for (i in 0..4) {
                    val tx = gaugeLeft + (gaugeRight - gaugeLeft) * (i / 4f)
                    val th = if (i == 2) 10f else 5f
                    drawLine(
                        color = if (i == 2) accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f),
                        start = Offset(tx, gaugeY - th),
                        end = Offset(tx, gaugeY + th),
                        strokeWidth = 1.4f,
                    )
                }

                // Bottom trapezoidal magnetic head bay
                val bayPath = Path().apply {
                    moveTo(w * 0.22f, h)
                    lineTo(w * 0.26f, h * 0.82f)
                    lineTo(w * 0.74f, h * 0.82f)
                    lineTo(w * 0.78f, h)
                    close()
                }
                drawPath(bayPath, Color(0xAA0C0E14))
                drawPath(bayPath, Color.White.copy(alpha = 0.14f), style = Stroke(width = 1.1f))
                // Capstan holes inside head bay
                drawCircle(Color(0xFF06070A), radius = h * 0.032f, center = Offset(w * 0.34f, h * 0.91f))
                drawCircle(Color(0xFF06070A), radius = h * 0.032f, center = Offset(w * 0.66f, h * 0.91f))
                drawCircle(Color.White.copy(alpha = 0.20f), radius = h * 0.032f, center = Offset(w * 0.34f, h * 0.91f), style = Stroke(width = 1f))
                drawCircle(Color.White.copy(alpha = 0.20f), radius = h * 0.032f, center = Offset(w * 0.66f, h * 0.91f), style = Stroke(width = 1f))
            }

            // Crisp Warm-Paper Archival Cassette Label Strip across the upper third
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.84f)
                    .padding(top = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF3EFE6))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SIDE A  ·  ONDUNE HI-FI 90",
                        color = Color(0xFF15161B).copy(alpha = 0.62f),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.8.sp,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFE5384F))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp),
                    ) {
                        Text(
                            text = qualityLabel,
                            color = Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = song.title,
                    color = Color(0xFF121318),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artistLine,
                    color = Color(0xFF555866),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Dual Warm-Tungsten Illuminated Analog VU Meters (L + R driven live by 32-bit DSP!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnalogVuMeterBox(
                channelLabel = "L · VU",
                levelProvider = { vuLeftState.floatValue },
                isPlaying = isPlaying,
                modifier = Modifier.weight(1f).fillMaxSize(),
            )
            AnalogVuMeterBox(
                channelLabel = "R · VU",
                levelProvider = { vuRightState.floatValue },
                isPlaying = isPlaying,
                modifier = Modifier.weight(1f).fillMaxSize(),
            )
        }
    }
}

private fun DrawScope.drawCassetteHub(
    center: Offset,
    radius: Float,
    angleRad: Float,
    accent: Color,
) {
    drawCircle(Color(0xFFEAE8E1), radius = radius, center = center)
    drawCircle(Color(0xFF12141B), radius = radius * 0.66f, center = center)
    // 6 radial mechanical drive teeth
    for (i in 0 until 6) {
        val a = angleRad + (i * PI / 3.0).toFloat()
        val p1 = Offset(center.x + cos(a) * radius * 0.60f, center.y + sin(a) * radius * 0.60f)
        val p2 = Offset(center.x + cos(a) * radius * 0.94f, center.y + sin(a) * radius * 0.94f)
        drawLine(
            color = if (i == 0) accent else Color(0xFF12141B),
            start = p1,
            end = p2,
            strokeWidth = radius * 0.22f,
            cap = StrokeCap.Butt,
        )
    }
    drawCircle(Color.White.copy(alpha = 0.22f), radius = radius * 0.34f, center = center)
}

@Composable
private fun AnalogVuMeterBox(
    channelLabel: String,
    levelProvider: () -> Float,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (isPlaying) {
                        listOf(Color(0xFF28221A), Color(0xFF1A1612))
                    } else {
                        listOf(Color(0xFF161820), Color(0xFF101218))
                    }
                )
            )
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), shape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pivot = Offset(w * 0.5f, h * 1.18f)
            val arcR = minOf(w * 0.48f, h * 0.95f)
            val startDeg = -132f
            val sweepDeg = 84f

            // Subtle warm tungsten glow behind needle when playing
            if (isPlaying) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x38FFB85C), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.42f),
                        radius = w * 0.52f,
                    ),
                    radius = w * 0.52f,
                    center = Offset(w * 0.5f, h * 0.42f),
                )
            }

            // Scale tick marks (-20 .. 0 .. +3 dB red zone)
            val totalTicks = 12
            for (i in 0..totalTicks) {
                val frac = i / totalTicks.toFloat()
                val deg = startDeg + sweepDeg * frac
                val rad = deg * PI / 180.0
                val isPeak = frac >= 0.72f
                val isMajor = i % 3 == 0
                val inner = arcR * (if (isMajor) 0.78f else 0.84f)
                val outer = arcR * 0.94f
                drawLine(
                    color = if (isPeak) Color(0xFFE5384F) else Color(0xFFF3E7D3).copy(alpha = if (isMajor) 0.78f else 0.36f),
                    start = Offset(pivot.x + (cos(rad) * inner).toFloat(), pivot.y + (sin(rad) * inner).toFloat()),
                    end = Offset(pivot.x + (cos(rad) * outer).toFloat(), pivot.y + (sin(rad) * outer).toFloat()),
                    strokeWidth = if (isMajor) 2.2f else 1.2f,
                    cap = StrokeCap.Round,
                )
            }

            // Live audio-driven precision VU needle
            val level = levelProvider().coerceIn(0f, 1f)
            val needleDeg = startDeg + sweepDeg * level
            val needleRad = needleDeg * PI / 180.0
            val tip = Offset(
                pivot.x + (cos(needleRad) * arcR * 0.92f).toFloat(),
                pivot.y + (sin(needleRad) * arcR * 0.92f).toFloat(),
            )
            drawLine(
                color = if (level >= 0.74f) Color(0xFFFF4D67) else Color(0xFFFFDFAA),
                start = pivot,
                end = tip,
                strokeWidth = 2.4f,
                cap = StrokeCap.Round,
            )
            drawCircle(Color(0xFF0E1015), radius = 6f, center = Offset(w * 0.5f, h * 0.98f))
        }

        Text(
            text = channelLabel,
            color = Color(0xFFF3E7D3).copy(alpha = 0.55f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, bottom = 5.dp),
        )
    }
}
