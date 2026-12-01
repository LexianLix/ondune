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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * AGSL RuntimeShader rendering a translucent acrylic liquid-filled / splatter split-color vinyl record
 * faithfully inspired by high-craft physical collector pressings:
 * - Translucent clear acrylic zones where the dark matte studio surface shows through
 * - Split organic fluid color blobs (deep obsidian ink on left, vivid splatter accent on right)
 * - Fine concentric vinyl micro-grooves + anisotropic acrylic specular reflections + crystal rim bevel
 */
private const val LIQUID_VINYL_AGSL = """
uniform float2 uSize;
uniform float uAngle;
uniform float4 uInkColor;
uniform float4 uSplatterColor;
uniform float4 uAccentHighlight;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(float2 p) {
    float v = 0.0;
    float amp = 0.52;
    for (int i = 0; i < 4; i++) {
        v += amp * vnoise(p);
        p = p * 2.06 + float2(1.7, 9.2);
        amp *= 0.5;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float2 center = uSize * 0.5;
    float radius = min(uSize.x, uSize.y) * 0.495;
    float2 p = (fragCoord - center) / radius;
    float r = length(p);

    if (r > 1.0) {
        return half4(0.0);
    }

    // Rotate material coordinates with the spinning platter (specular stays fixed to room lighting!)
    float ca = cos(-uAngle);
    float sa = sin(-uAngle);
    float2 rp = float2(p.x * ca - p.y * sa, p.x * sa + p.y * ca);

    // Clear translucent acrylic base
    float3 clearTint = float3(0.68, 0.72, 0.78);
    float baseAlpha = 0.22 + 0.08 * smoothstep(0.45, 0.98, r);

    // Split organic fluid / liquid-filled wave boundary + metaball-like splatter islands
    float warp = (fbm(rp * 2.35 + float2(1.4, -0.8)) - 0.5) * 0.55;
    float splitMask = smoothstep(-0.04, 0.04, rp.x + warp * 0.35);

    // Fluid density field for crisp liquid-filled silhouette blobs (leaving clear acrylic windows!)
    float n1 = fbm(rp * 2.15 + float2(3.1, 2.4));
    float n2 = fbm(rp * 3.85 - float2(1.9, 4.2));
    float radialBias = smoothstep(0.42, 0.94, r) * 0.24;
    float blobField = n1 * 0.72 + n2 * 0.28 + radialBias;

    // Distinct organic liquid islands on left (ink) & right (vibrant splatter color)
    float inkBlob = smoothstep(0.56, 0.615, blobField + 0.04 * sin(rp.y * 5.0)) * (1.0 - splitMask);
    float accentBlob = smoothstep(0.54, 0.595, blobField + 0.06 * cos(rp.y * 4.5 + 1.2)) * splitMask;
    // Outer ring liquid pooling near vinyl edge (authentic liquid-filled vinyl physics)
    float edgePool = smoothstep(0.84, 0.96, r) * smoothstep(0.36, 0.50, n1);
    inkBlob = clamp(inkBlob + edgePool * (1.0 - splitMask) * 0.85, 0.0, 1.0);
    accentBlob = clamp(accentBlob + edgePool * splitMask * 0.92, 0.0, 1.0);

    // Compose liquid pigments inside clear acrylic
    float3 col = clearTint * 0.26;
    float alpha = baseAlpha;

    col = mix(col, uInkColor.rgb, inkBlob * 0.94);
    alpha = mix(alpha, 0.94, inkBlob);

    // Subtle glossy depth shading inside vibrant splatter
    float3 splatterShaded = uSplatterColor.rgb * (0.90 + 0.16 * n2);
    col = mix(col, splatterShaded, accentBlob * 0.96);
    alpha = mix(alpha, 0.95, accentBlob);

    // Fine concentric vinyl micro-grooves (between label edge 0.44 and outer rim 0.97)
    float grooveZone = smoothstep(0.43, 0.46, r) * (1.0 - smoothstep(0.955, 0.985, r));
    float grooveFine = sin(r * 195.0) * 0.5 + 0.5;
    float grooveBand = sin(r * 24.0) * 0.5 + 0.5;
    float grooveMod = (grooveFine * 0.65 + grooveBand * 0.35 - 0.5) * grooveZone;
    col += grooveMod * 0.055;

    // Fixed room-lighting anisotropic specular reflections across the clear vinyl surface
    float viewAng = atan(p.y, p.x);
    float specA = pow(max(0.0, cos(viewAng * 2.0 + 0.95)), 7.0);
    float specB = pow(max(0.0, cos(viewAng * 2.0 - 2.15)), 14.0);
    float specWave = (specA * 0.42 + specB * 0.28) * grooveZone;
    // Extra glassy sheen on clear acrylic areas
    float clearFactor = 1.0 - max(inkBlob, accentBlob) * 0.55;
    col += float3(0.96, 0.98, 1.0) * specWave * (0.34 + 0.46 * clearFactor);
    alpha = clamp(alpha + specWave * 0.24, 0.0, 0.99);

    // Subtle crisp acrylic rim bevel & Fresnel edge highlight
    float outerRim = smoothstep(0.962, 0.992, r);
    float innerRim = smoothstep(0.935, 0.962, r) * (1.0 - outerRim);
    col += float3(0.92, 0.96, 1.0) * outerRim * 0.45;
    col -= float3(0.10) * innerRim;
    alpha = clamp(alpha + outerRim * 0.35, 0.0, 1.0);

    // Anti-aliased outer edge
    float edgeAA = 1.0 - smoothstep(0.988, 1.0, r);
    alpha *= edgeAA;

    return half4(col * alpha, alpha);
}
"""

/**
 * Picks a vivid collector-edition vinyl splatter color harmonized with the album artwork.
 * When the album cover is monochrome/low-saturation (like B&W photography in Image 2),
 * gracefully selects signature warm tangerine (#F46B25) so the liquid vinyl always shines!
 */
internal fun resolveLiquidSplatterColor(atmosphere: ArtworkAtmosphere): Color {
    val candidates = listOf(atmosphere.accent, atmosphere.primary, atmosphere.secondary)
    for (c in candidates) {
        val maxCh = max(c.red, max(c.green, c.blue))
        val minCh = min(c.red, min(c.green, c.blue))
        val sat = if (maxCh > 0.01f) (maxCh - minCh) / maxCh else 0f
        if (sat >= 0.34f && c.luminance() in 0.10f..0.78f) {
            return Color(
                red = (c.red * 1.12f).coerceIn(0f, 1f),
                green = (c.green * 1.06f).coerceIn(0f, 1f),
                blue = (c.blue * 1.06f).coerceIn(0f, 1f),
                alpha = 1f,
            )
        }
    }
    // Iconic warm collector tangerine for monochrome / noir album sleeves
    return Color(0xFFF36B24)
}

/**
 * The SOLE signature Ondune turntable stage faithfully recreating Image 2:
 * Left slightly-tilted physical cardboard album sleeve + right emerging translucent liquid-filled
 * splatter vinyl with rotating center pressing label + right mechanical brushed-silver tonearm
 * with luminous stylus glow.
 */
@Composable
fun LiquidVinylTurntableStage(
    song: Song,
    atmosphere: ArtworkAtmosphere,
    isPlaying: Boolean,
    richMotion: Boolean,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current

    // Physics-integrated turntable angular velocity (smooth spin-up & coast-down, zero angle jump!)
    var vinylAngleDeg by remember { mutableFloatStateOf(0f) }
    var currentAngularVel by remember { mutableFloatStateOf(0f) } // deg/sec

    LaunchedEffect(isPlaying, richMotion) {
        val targetVel = if (isPlaying) 32f else 0f // ~33⅓ RPM visual feel (11.2s / rev)
        var lastNanos = 0L
        while (isPlaying || currentAngularVel > 0.15f) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val accel = if (isPlaying) 2.8f else 3.2f
                    currentAngularVel += (targetVel - currentAngularVel) * (1f - kotlin.math.exp(-accel * dt))
                    vinylAngleDeg = (vinylAngleDeg + currentAngularVel * dt) % 360f
                }
                lastNanos = now
            }
        }
        currentAngularVel = 0f
    }

    // Tonearm mechanical pivot angle (0° parked outside -> 23.5° engaged in vinyl groove)
    val tonearmEngagement by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessLow,
        ),
        label = "tonearmEngage",
    )

    // Smoothly morph liquid vinyl splatter color across track transitions
    val targetSplatter = remember(atmosphere) { resolveLiquidSplatterColor(atmosphere) }
    val splatterColor by animateColorAsState(targetSplatter, tween(900), label = "vinylSplatter")
    val inkColor = Color(0xFF13151B)
    val stylusGlowColor by animateColorAsState(
        targetValue = if (isPlaying) Color(0xFF56C6FF) else Color.Transparent,
        animationSpec = tween(550),
        label = "stylusGlow",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.48f),
        contentAlignment = Alignment.Center,
    ) {
        val stageW = maxWidth
        val stageH = maxHeight
        // Sleeve size & vinyl diameter calibrated directly to Image 2 proportions
        val sleeveSize = minOf(stageH * 0.84f, stageW * 0.51f)
        val vinylSize = sleeveSize * 0.94f

        val vinylShader = remember {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching { RuntimeShader(LIQUID_VINYL_AGSL) }.getOrNull()
            } else {
                null
            }
        }

        // LAYER 1 (Right, tucked behind sleeve): Translucent Liquid-Filled Splatter Vinyl Record
        Box(
            modifier = Modifier
                .zIndex(1f)
                .size(vinylSize)
                .offset(x = sleeveSize * 0.36f, y = sleeveSize * 0.02f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlayPause()
                },
            contentAlignment = Alignment.Center,
        ) {
            // Soft cast shadow on studio surface beneath the vinyl
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.495f
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.Black.copy(alpha = 0.46f),
                        0.72f to Color.Black.copy(alpha = 0.28f),
                        0.96f to Color.Black.copy(alpha = 0.08f),
                        1.0f to Color.Transparent,
                        center = Offset(center.x + r * 0.06f, center.y + r * 0.09f),
                        radius = r * 1.12f,
                    ),
                    radius = r * 1.12f,
                    center = Offset(center.x + r * 0.06f, center.y + r * 0.09f),
                )

                // Translucent Liquid-Filled Vinyl Body (AGSL RuntimeShader on API 33+, Canvas fallback on API 31–32)
                if (vinylShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && richMotion) {
                    vinylShader.setFloatUniform("uSize", size.width, size.height)
                    vinylShader.setFloatUniform("uAngle", (vinylAngleDeg * PI / 180.0).toFloat())
                    vinylShader.setFloatUniform("uInkColor", inkColor.red, inkColor.green, inkColor.blue, 1f)
                    vinylShader.setFloatUniform("uSplatterColor", splatterColor.red, splatterColor.green, splatterColor.blue, 1f)
                    vinylShader.setFloatUniform("uAccentHighlight", 1f, 1f, 1f, 1f)
                    drawRect(brush = ShaderBrush(vinylShader))
                } else {
                    drawFallbackLiquidVinyl(
                        angleDeg = vinylAngleDeg,
                        inkColor = inkColor,
                        splatterColor = splatterColor,
                    )
                }
            }

            // Rotating Authentic Matte-Black Center Vinyl Pressing Label
            VinylCenterPressingLabel(
                title = song.title,
                artist = song.artistLine,
                rotationDeg = vinylAngleDeg,
                modifier = Modifier.size(vinylSize * 0.43f),
            )
        }

        // LAYER 2 (Left, foreground): Slightly Tilted Physical Cardboard Album Sleeve
        Box(
            modifier = Modifier
                .zIndex(2f)
                .size(sleeveSize)
                .offset(x = -sleeveSize * 0.34f, y = 0.dp)
                .graphicsLayer {
                    rotationZ = -3.4f
                }
                .drawBehind {
                    // Deep multi-layer physical drop shadow onto the studio table & tucked vinyl
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.36f),
                        topLeft = Offset(10.dp.toPx(), 14.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.22f),
                        topLeft = Offset(20.dp.toPx(), 24.dp.toPx()),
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
            // Subtle physical cardboard edge bevel & soft matte-sleeve light gradient
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Top-left gentle paper sheen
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
                // Right-side sleeve opening crease shadow
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.18f)),
                        startX = size.width * 0.94f,
                        endX = size.width,
                    ),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.18f),
                    cornerRadius = CornerRadius(3.5.dp.toPx()),
                    style = Stroke(width = 0.75.dp.toPx()),
                )
            }
        }

        // LAYER 3 (Far Right, top overlay): Physical Mechanical Tonearm + Luminous Stylus Glow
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
                .offset(x = sleeveSize * 0.36f, y = sleeveSize * 0.02f),
        )
    }
}

/**
 * High-craft Canvas fallback for translucent liquid-filled vinyl on Android 12 (API 31–32) or battery-saver mode.
 */
private fun DrawScope.drawFallbackLiquidVinyl(
    angleDeg: Float,
    inkColor: Color,
    splatterColor: Color,
) {
    val r = size.minDimension * 0.495f
    // Clear acrylic disc base
    drawCircle(
        color = Color(0x3CA8B4C6),
        radius = r,
        center = center,
    )
    rotate(angleDeg, pivot = center) {
        // Organic liquid ink islands on left half
        drawArc(
            color = inkColor.copy(alpha = 0.90f),
            startAngle = 105f,
            sweepAngle = 148f,
            useCenter = true,
            topLeft = Offset(center.x - r * 0.96f, center.y - r * 0.96f),
            size = Size(r * 1.92f, r * 1.92f),
        )
        // Clear cutout blobs inside ink side
        drawCircle(
            color = Color(0xFF424752).copy(alpha = 0.48f),
            radius = r * 0.24f,
            center = Offset(center.x - r * 0.56f, center.y - r * 0.12f),
        )
        // Vivid liquid splatter wave on right half
        drawArc(
            color = splatterColor.copy(alpha = 0.92f),
            startAngle = -78f,
            sweepAngle = 152f,
            useCenter = true,
            topLeft = Offset(center.x - r * 0.96f, center.y - r * 0.96f),
            size = Size(r * 1.92f, r * 1.92f),
        )
        drawCircle(
            color = Color(0xFF3E434D).copy(alpha = 0.46f),
            radius = r * 0.22f,
            center = Offset(center.x + r * 0.52f, center.y + r * 0.16f),
        )
    }
    // Fine concentric vinyl grooves
    for (i in 0..16) {
        val gr = r * (0.47f + i * 0.03f)
        drawCircle(
            color = Color.White.copy(alpha = if (i % 3 == 0) 0.07f else 0.035f),
            radius = gr,
            center = center,
            style = Stroke(width = 0.6.dp.toPx()),
        )
    }
    // Fixed room specular highlights
    drawArc(
        brush = Brush.sweepGradient(
            0.0f to Color.Transparent,
            0.12f to Color.White.copy(alpha = 0.26f),
            0.22f to Color.Transparent,
            0.60f to Color.Transparent,
            0.70f to Color.White.copy(alpha = 0.22f),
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
    // Crisp clear acrylic rim bevel
    drawCircle(
        color = Color.White.copy(alpha = 0.34f),
        radius = r - 0.8.dp.toPx(),
        center = center,
        style = Stroke(width = 1.2.dp.toPx()),
    )
}

/**
 * Authentic matte-black paper center vinyl pressing label (spinning smoothly with the platter).
 */
@Composable
private fun VinylCenterPressingLabel(
    title: String,
    artist: String,
    rotationDeg: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = rotationDeg },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.5f
            // Deep charcoal-black matte vinyl paper disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1F2127), Color(0xFF14161B)),
                    center = center,
                    radius = r,
                ),
                radius = r,
            )
            // Outer fine paper edge
            drawCircle(
                color = Color.White.copy(alpha = 0.18f),
                radius = r,
                style = Stroke(width = 0.6.dp.toPx()),
            )
            // Signature crisp inner white ring (just like Image 2!)
            drawCircle(
                color = Color.White.copy(alpha = 0.82f),
                radius = r * 0.90f,
                style = Stroke(width = 0.85.dp.toPx()),
            )
            // Delicate pressing micro-ticks along top & bottom of inner ring
            for (deg in listOf(-90, -82, -98, 90, 84, 96)) {
                val rad = deg * PI / 180.0
                val p1 = Offset(
                    center.x + (r * 0.82f * cos(rad)).toFloat(),
                    center.y + (r * 0.82f * sin(rad)).toFloat(),
                )
                val p2 = Offset(
                    center.x + (r * 0.86f * cos(rad)).toFloat(),
                    center.y + (r * 0.86f * sin(rad)).toFloat(),
                )
                drawLine(Color.White.copy(alpha = 0.45f), p1, p2, strokeWidth = 0.8.dp.toPx())
            }
            // Tiny micro barcode mark at bottom of label
            val barY = center.y + r * 0.72f
            val barStartX = center.x - r * 0.14f
            for (b in 0..8) {
                val bx = barStartX + b * (r * 0.034f)
                val bw = if (b % 3 == 0) 1.2.dp.toPx() else 0.6.dp.toPx()
                drawLine(
                    color = Color.White.copy(alpha = 0.62f),
                    start = Offset(bx, barY),
                    end = Offset(bx, barY + r * 0.08f),
                    strokeWidth = bw,
                )
            }
            // Center metallic spindle ring + dark hole
            drawCircle(
                color = Color.White.copy(alpha = 0.30f),
                radius = r * 0.075f,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = Color(0xFF0A0C10),
                radius = r * 0.058f,
            )
        }

        // Song Title (above spindle) & Artist (below spindle)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 10.sp,
                lineHeight = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp)) // Clears the exact center spindle hole
            Text(
                text = artist,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 7.5.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Physical mechanical tonearm (translucent oval base mount + matte black pivot housing +
 * brushed silver metal tube + angled black headshell + luminous stylus glow on vinyl).
 */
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
        // Anchor pivot at upper-right rim of the vinyl platter (matching Image 2 exactly!)
        val pivot = Offset(w * 0.94f, h * 0.19f)

        // 1. Translucent smoked-glass oval mounting pad beneath the pivot
        val padW = w * 0.22f
        val padH = h * 0.32f
        drawOval(
            color = Color.White.copy(alpha = 0.08f),
            topLeft = Offset(pivot.x - padW * 0.48f, pivot.y - padH * 0.24f),
            size = Size(padW, padH),
        )
        drawOval(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = Offset(pivot.x - padW * 0.48f, pivot.y - padH * 0.24f),
            size = Size(padW, padH),
            style = Stroke(width = 0.7.dp.toPx()),
        )

        // Arm swings smoothly inward from parked (+10° outward) to active groove (+23° inward)
        val swingDeg = -4f + engagement * 24f

        rotate(degrees = swingDeg, pivot = pivot) {
            val armLen = h * 0.62f
            val armEnd = Offset(pivot.x - w * 0.16f, pivot.y + armLen)
            val stylusTip = Offset(armEnd.x - w * 0.055f, armEnd.y + h * 0.045f)

            // 2. Soft drop shadow of the tonearm onto the translucent vinyl
            val shadowShift = Offset(5.dp.toPx(), 7.dp.toPx())
            drawLine(
                color = Color.Black.copy(alpha = 0.34f),
                start = pivot + shadowShift,
                end = armEnd + shadowShift,
                strokeWidth = 5.5.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // 3. Luminous Stylus Glow blooming onto the vinyl right under the needle when playing!
            if (engagement > 0.2f && stylusGlowColor.alpha > 0.01f) {
                val glowAlpha = ((engagement - 0.2f) / 0.8f).coerceIn(0f, 1f) * 0.55f
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to stylusGlowColor.copy(alpha = glowAlpha),
                        0.45f to stylusGlowColor.copy(alpha = glowAlpha * 0.38f),
                        1.0f to Color.Transparent,
                        center = stylusTip,
                        radius = w * 0.14f,
                    ),
                    radius = w * 0.14f,
                    center = stylusTip,
                )
            }

            // 4. Brushed silver metallic cylindrical arm tube
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF9EA4B0), Color(0xFFF3F6FA), Color(0xFF7B818E)),
                    start = Offset(pivot.x - 4.dp.toPx(), pivot.y),
                    end = Offset(pivot.x + 4.dp.toPx(), pivot.y),
                ),
                start = pivot,
                end = armEnd,
                strokeWidth = 4.2.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // 5. Matte-black pivot counterweight & collar block
            val blockPath = Path().apply {
                moveTo(pivot.x - 9.dp.toPx(), pivot.y - 10.dp.toPx())
                lineTo(pivot.x + 9.dp.toPx(), pivot.y - 6.dp.toPx())
                lineTo(pivot.x + 6.dp.toPx(), pivot.y + 12.dp.toPx())
                lineTo(pivot.x - 10.dp.toPx(), pivot.y + 8.dp.toPx())
                close()
            }
            drawPath(blockPath, color = Color(0xFF15181F))
            drawPath(
                blockPath,
                color = Color.White.copy(alpha = 0.20f),
                style = Stroke(width = 0.75.dp.toPx(), join = StrokeJoin.Round),
            )
            // Collar sleeve
            drawLine(
                color = Color(0xFF1D2028),
                start = pivot,
                end = Offset(pivot.x - w * 0.035f, pivot.y + h * 0.12f),
                strokeWidth = 6.5.dp.toPx(),
                cap = StrokeCap.Butt,
            )

            // 6. Angled matte-black headshell + cartridge + needle pin
            val headEnd = Offset(armEnd.x - w * 0.07f, armEnd.y + h * 0.065f)
            drawLine(
                color = Color(0xFF13151B),
                start = Offset(armEnd.x + w * 0.01f, armEnd.y - h * 0.015f),
                end = headEnd,
                strokeWidth = 8.5.dp.toPx(),
                cap = StrokeCap.Square,
            )
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(armEnd.x + w * 0.01f, armEnd.y - h * 0.015f),
                end = headEnd,
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Tiny side finger-lift lever on headshell (authentic turntable detail!)
            drawLine(
                color = Color(0xFF1C2029),
                start = Offset(armEnd.x - w * 0.02f, armEnd.y + h * 0.03f),
                end = Offset(armEnd.x + w * 0.02f, armEnd.y + h * 0.08f),
                strokeWidth = 2.0.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
