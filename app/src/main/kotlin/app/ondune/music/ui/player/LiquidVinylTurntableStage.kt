package app.ondune.music.ui.player

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.ArtworkAtmosphere
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.theme.artistLine
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Photorealistic AGSL RuntimeShader for Collector Liquid-Filled / Split-Splatter Clear Vinyl (Image 2):
 * - Smooth organic metaball liquid pools (zero noisy static!) with crystal-clear acrylic air windows
 * - Crisp split axis: glossy obsidian-black liquid on left half, vibrant collector accent on right half
 * - Real clear-acrylic optical highlights (sharp curved chrome reflection bands + beveled glass rim)
 * - Ultra-fine concentric vinyl grooves
 */
private const val LIQUID_VINYL_METABALL_AGSL = """
uniform float2 uSize;
uniform float uAngle;
uniform float uEnergy;
uniform float4 uInkColor;
uniform float4 uSplatterColor;

float metaball(float2 p, float2 c, float rad) {
    float2 d = p - c;
    return (rad * rad) / (dot(d, d) + 0.0025);
}

half4 main(float2 fragCoord) {
    float2 center = uSize * 0.5;
    float radius = min(uSize.x, uSize.y) * 0.495;
    float2 p = (fragCoord - center) / radius;
    float r = length(p);

    if (r > 1.0) {
        return half4(0.0);
    }

    // Rotate vinyl pigment coordinates with platter rotation; keep room lighting fixed!
    float ca = cos(-uAngle);
    float sa = sin(-uAngle);
    float2 rp = float2(p.x * ca - p.y * sa, p.x * sa + p.y * ca);
    float pulse = 1.0 + uEnergy * 0.14;

    // Smooth split-vinyl center seam with subtle organic curve (like hand-poured split vinyl!)
    float splitCurve = rp.x + (0.035 + uEnergy * 0.016) * sin(rp.y * 5.2 + 0.6);
    float rightHalf = smoothstep(-0.014, 0.014, splitCurve);

    // Sculpted metaball liquid-filled pools matching Image 2's smooth glossy organic voids & islands:
    // Clear "air bubble" cutouts carved out of both halves so the studio surface shines through!
    float leftFluid =
        metaball(rp, float2(-0.62, -0.62), 0.34 * pulse) +
        metaball(rp, float2(-0.22, -0.78), 0.28 * pulse) +
        metaball(rp, float2(-0.78,  0.18), 0.30 * pulse) +
        metaball(rp, float2(-0.46,  0.64), 0.33 * pulse) +
        metaball(rp, float2(-0.18,  0.84), 0.25 * pulse) +
        metaball(rp, float2(-0.34, -0.34), 0.21 * pulse);

    // Carve clean transparent acrylic pockets on left side (just like Image 2!)
    float leftVoid =
        metaball(rp, float2(-0.66, -0.14), 0.24) +
        metaball(rp, float2(-0.56,  0.28), 0.22) +
        metaball(rp, float2(-0.26,  0.48), 0.16);
    float inkMask = smoothstep(0.95, 1.06, leftFluid - leftVoid * 0.72) * (1.0 - rightHalf);

    // Right half: bold smooth tangerine/accent liquid waves pooling around clear acrylic windows
    float rightFluid =
        metaball(rp, float2( 0.26, -0.78), 0.33 * pulse) +
        metaball(rp, float2( 0.68, -0.46), 0.34 * pulse) +
        metaball(rp, float2( 0.84,  0.12), 0.30 * pulse) +
        metaball(rp, float2( 0.64,  0.60), 0.35 * pulse) +
        metaball(rp, float2( 0.22,  0.80), 0.28 * pulse) +
        metaball(rp, float2( 0.36,  0.14), 0.19 * pulse);

    float rightVoid =
        metaball(rp, float2( 0.56, -0.02), 0.25) +
        metaball(rp, float2( 0.42,  0.44), 0.21) +
        metaball(rp, float2( 0.16, -0.48), 0.16);
    float accentMask = smoothstep(0.92, 1.04, rightFluid - rightVoid * 0.72) * rightHalf;

    // Subtle crisp liquid edge pooling along the very outer rim of the record
    float rimPool = smoothstep(0.90, 0.965, r);
    inkMask = clamp(inkMask + rimPool * (1.0 - rightHalf) * 0.55, 0.0, 1.0);
    accentMask = clamp(accentMask + rimPool * rightHalf * 0.88, 0.0, 1.0);

    // Clear transparent acrylic base (genuinely see-through!)
    float3 col = float3(0.76, 0.80, 0.86) * 0.22;
    float alpha = 0.20 + 0.12 * smoothstep(0.42, 0.98, r);

    // Layer glossy ink liquid with slight internal sheen
    float3 inkLit = uInkColor.rgb * (0.92 + 0.18 * smoothstep(0.45, 0.95, r));
    col = mix(col, inkLit, inkMask * 0.96);
    alpha = mix(alpha, 0.96, inkMask);

    // Layer vivid collector splatter liquid with rich translucent edge depth + gentle beat glow
    float3 accentLit = uSplatterColor.rgb * (0.94 + 0.14 * (1.0 - r * 0.3) + uEnergy * 0.16);
    col = mix(col, accentLit, accentMask * 0.96);
    alpha = mix(alpha, 0.96, accentMask);

    // Fine concentric vinyl micro-grooves
    float grooveZone = smoothstep(0.435, 0.46, r) * (1.0 - smoothstep(0.955, 0.985, r));
    float grooveFine = sin(r * 210.0) * 0.5 + 0.5;
    float grooveMid = sin(r * 34.0) * 0.5 + 0.5;
    float grooveShade = (grooveFine * 0.65 + grooveMid * 0.35 - 0.5) * grooveZone;
    col += grooveShade * 0.055;

    // Iconic curved bright acrylic specular glare (fixed to room studio lamps — Image 2 look!)
    float viewAng = atan(p.y, p.x);
    float clearZone = 1.0 - max(inkMask, accentMask) * 0.65;
    // Broad soft diagonal gloss sweep
    float specBroad = pow(max(0.0, cos(viewAng * 2.0 + 1.15)), 5.0) * grooveZone;
    // Razor-bright clear-acrylic highlight stripe (seen at 9-10 o'clock in Image 2!)
    float specSharp = pow(max(0.0, cos(viewAng * 2.0 - 0.52)), 18.0) * grooveZone;
    float specTotal = specBroad * (0.36 + uEnergy * 0.12) + specSharp * (0.52 + 0.48 * clearZone);
    col += float3(0.98, 0.99, 1.0) * specTotal;
    alpha = clamp(alpha + specTotal * 0.32, 0.0, 0.99);

    // Crisp outer beveled clear-acrylic lip
    float rimHighlight = smoothstep(0.968, 0.992, r);
    float rimGroove = smoothstep(0.945, 0.968, r) * (1.0 - rimHighlight);
    col += float3(0.94, 0.97, 1.0) * rimHighlight * (0.55 + uEnergy * 0.22);
    col -= float3(0.12) * rimGroove;
    alpha = clamp(alpha + rimHighlight * 0.40, 0.0, 1.0);

    // Clean AA outer boundary
    float edgeAA = 1.0 - smoothstep(0.988, 1.0, r);
    alpha *= edgeAA;

    return half4(col * alpha, alpha);
}
"""

internal fun resolveLiquidSplatterColor(atmosphere: ArtworkAtmosphere): Color {
    val candidates = listOf(atmosphere.accent, atmosphere.primary, atmosphere.secondary)
    for (c in candidates) {
        val maxCh = max(c.red, max(c.green, c.blue))
        val minCh = min(c.red, min(c.green, c.blue))
        val sat = if (maxCh > 0.01f) (maxCh - minCh) / maxCh else 0f
        if (sat >= 0.34f && c.luminance() in 0.12f..0.76f) {
            return Color(
                red = (c.red * 1.14f).coerceIn(0f, 1f),
                green = (c.green * 1.06f).coerceIn(0f, 1f),
                blue = (c.blue * 1.04f).coerceIn(0f, 1f),
                alpha = 1f,
            )
        }
    }
    // Signature collector tangerine for B&W / low-saturation album covers (exact Image 2 vibe!)
    return Color(0xFFF36B24)
}

/**
 * Large, commanding, gallery-grade Image-2 Turntable Stage:
 * - Sized generously edge-to-edge (~80% larger visual area than v0.5.0-alpha.1!)
 * - Soft luminous studio-graphite halo behind the disc so the clear acrylic vinyl & sleeve shadow pop
 * - Metaball Liquid-Filled / Split-Splatter AGSL Vinyl + Readable Center Pressing Label + Mechanical Tonearm
 */
@Composable
fun LiquidVinylTurntableStage(
    song: Song,
    atmosphere: ArtworkAtmosphere,
    isPlaying: Boolean,
    richMotion: Boolean,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    audioEnergy: Float = 0f,
    audioEnergyProvider: (() -> Float)? = null,
) {
    val haptic = LocalHapticFeedback.current

    // Keep vinyl platter angle inside State and read ONLY in Canvas / graphicsLayer (zero recompositions!)
    val vinylAngleState = remember { mutableFloatStateOf(0f) }
    var currentAngularVel = remember { 0f }

    LaunchedEffect(isPlaying, richMotion) {
        val targetVel = if (isPlaying) 32f else 0f // Smooth 33⅓ RPM visual feel
        var lastNanos = 0L
        while (isPlaying || currentAngularVel > 0.15f) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val accel = if (isPlaying) 2.9f else 3.3f
                    currentAngularVel += (targetVel - currentAngularVel) * (1f - exp(-accel * dt))
                    vinylAngleState.floatValue = (vinylAngleState.floatValue + currentAngularVel * dt) % 360f
                }
                lastNanos = now
            }
        }
        currentAngularVel = 0f
    }

    val tonearmEngagement by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "tonearmEngage",
    )

    val targetSplatter = remember(atmosphere) { resolveLiquidSplatterColor(atmosphere) }
    val splatterColor by animateColorAsState(targetSplatter, tween(900), label = "vinylSplatter")
    val inkColor = Color(0xFF14161B)
    val stylusGlowColor by animateColorAsState(
        targetValue = if (isPlaying) Color(0xFF56C8FF) else Color.Transparent,
        animationSpec = tween(550),
        label = "stylusGlow",
    )

    // Generous aspect ratio (~1.24f) so Sleeve + Vinyl fill huge vertical & horizontal presence on phones!
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.24f),
        contentAlignment = Alignment.Center,
    ) {
        val stageW = maxWidth
        val stageH = maxHeight
        // Dramatically larger Sleeve (~61% of full width!) & Vinyl (~59% of full width!)
        // cleanly interlocked just like Image 2 while keeping tonearm safely inside the frame!
        val sleeveSize = minOf(stageH * 0.88f, stageW * 0.59f)
        val vinylSize = sleeveSize * 0.96f

        val vinylShader = remember {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching { RuntimeShader(LIQUID_VINYL_METABALL_AGSL) }.getOrNull()
            } else {
                null
            }
        }
        val vinylBrush = remember(vinylShader) {
            if (vinylShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ShaderBrush(vinylShader)
            } else null
        }
        val readEnergy = audioEnergyProvider ?: { audioEnergy }

        // Studio graphite spotlight halo behind turntable so transparent acrylic vinyl & sleeve shadows POP!
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to Color(0x4D7A808A),
                    0.52f to Color(0x28565B64),
                    1.0f to Color.Transparent,
                    center = Offset(size.width * 0.58f, size.height * 0.50f),
                    radius = size.minDimension * 0.68f,
                ),
                radius = size.minDimension * 0.68f,
                center = Offset(size.width * 0.58f, size.height * 0.50f),
            )
        }

        // LAYER 1 (Right, emerging ~64% out from behind sleeve): HUGE Translucent Liquid-Filled Vinyl
        Box(
            modifier = Modifier
                .zIndex(1f)
                .size(vinylSize)
                .offset(x = stageW * 0.165f, y = sleeveSize * 0.015f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlayPause()
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.495f
                // Realistic cast shadow on the graphite studio surface
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.Black.copy(alpha = 0.52f),
                        0.72f to Color.Black.copy(alpha = 0.30f),
                        0.96f to Color.Black.copy(alpha = 0.08f),
                        1.0f to Color.Transparent,
                        center = Offset(center.x + r * 0.05f, center.y + r * 0.08f),
                        radius = r * 1.12f,
                    ),
                    radius = r * 1.12f,
                    center = Offset(center.x + r * 0.05f, center.y + r * 0.08f),
                )

                val angleDeg = vinylAngleState.floatValue
                if (vinylShader != null && vinylBrush != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && richMotion) {
                    vinylShader.setFloatUniform("uSize", size.width, size.height)
                    vinylShader.setFloatUniform("uAngle", (angleDeg * PI / 180.0).toFloat())
                    vinylShader.setFloatUniform("uEnergy", readEnergy().coerceIn(0f, 1.2f))
                    vinylShader.setFloatUniform("uInkColor", inkColor.red, inkColor.green, inkColor.blue, 1f)
                    vinylShader.setFloatUniform("uSplatterColor", splatterColor.red, splatterColor.green, splatterColor.blue, 1f)
                    drawRect(brush = vinylBrush)
                } else {
                    drawFallbackLiquidVinyl(
                        angleDeg = angleDeg,
                        inkColor = inkColor,
                        splatterColor = splatterColor,
                    )
                }
            }

            VinylCenterPressingLabel(
                title = song.title,
                artist = song.artistLine,
                rotationProvider = { vinylAngleState.floatValue },
                modifier = Modifier.size(vinylSize * 0.44f),
            )
        }

        // LAYER 2 (Left foreground): Commanding Physical Cardboard Album Sleeve
        Box(
            modifier = Modifier
                .zIndex(2f)
                .size(sleeveSize)
                .offset(x = -stageW * 0.215f, y = 0.dp)
                .graphicsLayer {
                    rotationZ = -3.6f
                }
                .drawBehind {
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.44f),
                        topLeft = Offset(10.dp.toPx(), 14.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.24f),
                        topLeft = Offset(22.dp.toPx(), 24.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(6.dp.toPx()),
                    )
                }
                .clip(RoundedCornerShape(3.5.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlayPause()
                },
        ) {
            OnduneArtwork(
                url = song.coverUrl,
                contentDescription = song.title,
                shape = RoundedCornerShape(3.5.dp),
                borderWidth = 0.dp,
                modifier = Modifier.fillMaxSize(),
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Soft paper-sleeve sheen & opening-edge depth crease
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.10f),
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f)),
                        startX = size.width * 0.94f,
                        endX = size.width,
                    ),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.20f),
                    cornerRadius = CornerRadius(3.5.dp.toPx()),
                    style = Stroke(width = 0.75.dp.toPx()),
                )
            }
        }

        // LAYER 3 (Far Right, overlapping vinyl rim): Architectural Brushed-Silver Mechanical Tonearm
        MechanicalTonearmOverlay(
            engagement = tonearmEngagement,
            stylusGlowColor = stylusGlowColor,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTogglePlayPause()
            },
            modifier = Modifier
                .zIndex(3f)
                .size(vinylSize)
                .offset(x = stageW * 0.165f, y = sleeveSize * 0.015f),
        )
    }
}

private fun DrawScope.drawFallbackLiquidVinyl(
    angleDeg: Float,
    inkColor: Color,
    splatterColor: Color,
) {
    val r = size.minDimension * 0.495f
    drawCircle(color = Color(0x46B8C4D4), radius = r, center = center)
    rotate(angleDeg, pivot = center) {
        drawArc(
            color = inkColor.copy(alpha = 0.94f),
            startAngle = 98f,
            sweepAngle = 160f,
            useCenter = true,
            topLeft = Offset(center.x - r * 0.96f, center.y - r * 0.96f),
            size = Size(r * 1.92f, r * 1.92f),
        )
        drawCircle(
            color = Color(0xFF555B66).copy(alpha = 0.56f),
            radius = r * 0.23f,
            center = Offset(center.x - r * 0.56f, center.y - r * 0.12f),
        )
        drawArc(
            color = splatterColor.copy(alpha = 0.95f),
            startAngle = -82f,
            sweepAngle = 160f,
            useCenter = true,
            topLeft = Offset(center.x - r * 0.96f, center.y - r * 0.96f),
            size = Size(r * 1.92f, r * 1.92f),
        )
        drawCircle(
            color = Color(0xFF555B66).copy(alpha = 0.56f),
            radius = r * 0.22f,
            center = Offset(center.x + r * 0.54f, center.y + r * 0.06f),
        )
    }
    for (i in 0..18) {
        val gr = r * (0.47f + i * 0.027f)
        drawCircle(
            color = Color.White.copy(alpha = if (i % 3 == 0) 0.08f else 0.035f),
            radius = gr,
            center = center,
            style = Stroke(width = 0.6.dp.toPx()),
        )
    }
    drawArc(
        brush = Brush.sweepGradient(
            0.0f to Color.Transparent,
            0.12f to Color.White.copy(alpha = 0.34f),
            0.22f to Color.Transparent,
            0.60f to Color.Transparent,
            0.70f to Color.White.copy(alpha = 0.28f),
            0.80f to Color.Transparent,
            1.0f to Color.Transparent,
        ),
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.72f, center.y - r * 0.72f),
        size = Size(r * 1.44f, r * 1.44f),
        style = Stroke(width = r * 0.46f),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.42f),
        radius = r - 0.8.dp.toPx(),
        center = center,
        style = Stroke(width = 1.3.dp.toPx()),
    )
}

@Composable
private fun VinylCenterPressingLabel(
    title: String,
    artist: String,
    rotationProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.graphicsLayer { rotationZ = rotationProvider() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.5f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF21242B), Color(0xFF13151A)),
                    center = center,
                    radius = r,
                ),
                radius = r,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.20f),
                radius = r,
                style = Stroke(width = 0.7.dp.toPx()),
            )
            // Iconic crisp white pressing ring
            drawCircle(
                color = Color.White.copy(alpha = 0.86f),
                radius = r * 0.90f,
                style = Stroke(width = 0.95.dp.toPx()),
            )
            // Pressing micro-credits ticks around ring
            for (deg in listOf(-90, -82, -98, 90, 84, 96, 0, 180)) {
                val rad = deg * PI / 180.0
                val p1 = Offset(
                    center.x + (r * 0.81f * cos(rad)).toFloat(),
                    center.y + (r * 0.81f * sin(rad)).toFloat(),
                )
                val p2 = Offset(
                    center.x + (r * 0.86f * cos(rad)).toFloat(),
                    center.y + (r * 0.86f * sin(rad)).toFloat(),
                )
                drawLine(Color.White.copy(alpha = 0.45f), p1, p2, strokeWidth = 0.85.dp.toPx())
            }
            // Tiny barcode at bottom of center label
            val barY = center.y + r * 0.70f
            val barStartX = center.x - r * 0.14f
            for (b in 0..8) {
                val bx = barStartX + b * (r * 0.034f)
                val bw = if (b % 3 == 0) 1.3.dp.toPx() else 0.65.dp.toPx()
                drawLine(
                    color = Color.White.copy(alpha = 0.68f),
                    start = Offset(bx, barY),
                    end = Offset(bx, barY + r * 0.09f),
                    strokeWidth = bw,
                )
            }
            // Center spindle collar & hole
            drawCircle(
                color = Color.White.copy(alpha = 0.36f),
                radius = r * 0.075f,
                style = Stroke(width = 1.1.dp.toPx()),
            )
            drawCircle(color = Color(0xFF0A0C10), radius = r * 0.056f)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 11.5.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(17.dp))
            Text(
                text = artist,
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 9.sp,
                lineHeight = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MechanicalTonearmOverlay(
    engagement: Float,
    stylusGlowColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
        ),
    ) {
        val w = size.width
        val h = size.height
        val pivot = Offset(w * 0.94f, h * 0.18f)

        // Translucent frosted oval base mount pad
        val padW = w * 0.22f
        val padH = h * 0.34f
        drawOval(
            color = Color.White.copy(alpha = 0.09f),
            topLeft = Offset(pivot.x - padW * 0.48f, pivot.y - padH * 0.22f),
            size = Size(padW, padH),
        )
        drawOval(
            color = Color.White.copy(alpha = 0.20f),
            topLeft = Offset(pivot.x - padW * 0.48f, pivot.y - padH * 0.22f),
            size = Size(padW, padH),
            style = Stroke(width = 0.75.dp.toPx()),
        )

        val swingDeg = -4f + engagement * 24f

        rotate(degrees = swingDeg, pivot = pivot) {
            val armLen = h * 0.64f
            val armEnd = Offset(pivot.x - w * 0.165f, pivot.y + armLen)
            val stylusTip = Offset(armEnd.x - w * 0.06f, armEnd.y + h * 0.048f)

            // Soft drop shadow cast onto the vinyl
            val shadowShift = Offset(6.dp.toPx(), 8.dp.toPx())
            drawLine(
                color = Color.Black.copy(alpha = 0.38f),
                start = pivot + shadowShift,
                end = armEnd + shadowShift,
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // Ethereal stylus needle glow blooming onto translucent acrylic vinyl
            if (engagement > 0.2f && stylusGlowColor.alpha > 0.01f) {
                val glowAlpha = ((engagement - 0.2f) / 0.8f).coerceIn(0f, 1f) * 0.62f
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to stylusGlowColor.copy(alpha = glowAlpha),
                        0.45f to stylusGlowColor.copy(alpha = glowAlpha * 0.38f),
                        1.0f to Color.Transparent,
                        center = stylusTip,
                        radius = w * 0.16f,
                    ),
                    radius = w * 0.16f,
                    center = stylusTip,
                )
            }

            // Brushed metallic silver cylindrical arm tube
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF9EA5B2), Color(0xFFF6F9FC), Color(0xFF727885)),
                    start = Offset(pivot.x - 4.5.dp.toPx(), pivot.y),
                    end = Offset(pivot.x + 4.5.dp.toPx(), pivot.y),
                ),
                start = pivot,
                end = armEnd,
                strokeWidth = 4.8.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // Matte-black machined pivot head & counterweight block
            val blockPath = Path().apply {
                moveTo(pivot.x - 10.dp.toPx(), pivot.y - 11.dp.toPx())
                lineTo(pivot.x + 10.dp.toPx(), pivot.y - 6.dp.toPx())
                lineTo(pivot.x + 7.dp.toPx(), pivot.y + 13.dp.toPx())
                lineTo(pivot.x - 11.dp.toPx(), pivot.y + 8.dp.toPx())
                close()
            }
            drawPath(blockPath, color = Color(0xFF14171E))
            drawPath(
                blockPath,
                color = Color.White.copy(alpha = 0.22f),
                style = Stroke(width = 0.8.dp.toPx(), join = StrokeJoin.Round),
            )
            drawLine(
                color = Color(0xFF1C2029),
                start = pivot,
                end = Offset(pivot.x - w * 0.036f, pivot.y + h * 0.125f),
                strokeWidth = 7.2.dp.toPx(),
                cap = StrokeCap.Butt,
            )

            // Angled matte-black headshell + cartridge + finger-lift pin
            val headEnd = Offset(armEnd.x - w * 0.075f, armEnd.y + h * 0.068f)
            drawLine(
                color = Color(0xFF12141A),
                start = Offset(armEnd.x + w * 0.01f, armEnd.y - h * 0.015f),
                end = headEnd,
                strokeWidth = 9.5.dp.toPx(),
                cap = StrokeCap.Square,
            )
            drawLine(
                color = Color.White.copy(alpha = 0.24f),
                start = Offset(armEnd.x + w * 0.01f, armEnd.y - h * 0.015f),
                end = headEnd,
                strokeWidth = 1.3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Tiny visible needle pin & finger-lift lever
            drawLine(
                color = Color(0xFF101319),
                start = Offset(armEnd.x - w * 0.02f, armEnd.y + h * 0.03f),
                end = Offset(armEnd.x + w * 0.025f, armEnd.y + h * 0.088f),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
