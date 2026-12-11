package app.ondune.music.ui.graphics

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Shared Backdrop HazeState supplied by OnduneApp's living vibrant mesh canvas,
 * enabling ultra-clear optical Liquid Glass refraction on every screen.
 */
val LocalAppHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Liquid Glass 2.0 Optical SDF Shader (Android 13+ AGSL):
 * Inspired by liquidglass.onemorethink.dev's physical rounded-box bevel optics:
 * - True 2D Rounded-Box SDF bevel normal & Fresnel grazing reflection
 * - Subtle RGB prism dispersion along curved corners + top specular caustic crescent
 * - Interactive press glow (`uPress`) that brightens internal caustics when touched
 */
private const val LIQUID_GLASS_CRYSTAL_AGSL = """
uniform float2 uResolution;
uniform float uDark;
uniform float uRadius;
uniform float uPress;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half4 main(float2 fragCoord) {
    float2 res = max(uResolution, float2(2.0, 2.0));
    float2 halfSize = res * 0.5;
    float2 p = fragCoord - halfSize;
    float r = clamp(uRadius, 4.0, min(halfSize.x, halfSize.y));
    float d = sdRoundedBox(p, halfSize, r);

    // Distance inward from border in pixels
    float inward = max(0.0, -d);
    float bevelPx = clamp(min(res.x, res.y) * 0.24, 6.0, 22.0);
    float bevel = smoothstep(bevelPx, 0.0, inward);
    float razorRim = smoothstep(2.4, 0.0, inward);

    // Normalized directional normal pointing toward edge
    float2 uv = fragCoord / res;
    float2 nDir = normalize(p / max(halfSize, float2(1.0, 1.0)) + float2(0.0001));
    float topCatch = pow(max(0.0, -nDir.y * 0.82 - nDir.x * 0.42 + 0.35), 2.4);
    float bottomCaustic = pow(max(0.0, nDir.y * 0.85 + nDir.x * 0.32 + 0.12), 3.0) * bevel;

    // Chromatic RGB dispersion along the bevel band
    float angle = clamp(uv.x * 0.55 + uv.y * 0.45, 0.0, 1.0);
    half3 prismCool = half3(0.68, 0.92, 1.0);
    half3 prismWarm = half3(1.0, 0.82, 0.96);
    half3 prism = mix(prismCool, prismWarm, half(angle));

    // Top specular crescent inside the lens
    float topCrescent = smoothstep(0.46, 0.0, uv.y) * smoothstep(0.0, 0.14, uv.y) * (1.0 - abs(uv.x - 0.5) * 1.15);
    topCrescent = max(0.0, topCrescent);

    float pressBoost = 1.0 + uPress * 0.65;
    float baseStrength = mix(0.24, 0.20, uDark) * pressBoost;
    float alpha = (razorRim * 0.58 + bevel * (0.20 + topCatch * 0.36) + bottomCaustic * 0.24 + topCrescent * 0.14) * baseStrength;
    half3 col = mix(half3(1.0), prism, half(bevel * 0.58));
    col = mix(col, half3(1.0), half(razorRim * 0.62 + topCatch * 0.25));
    return half4(col * half(alpha), half(clamp(alpha, 0.0, 0.62)));
}
"""

/**
 * Real Optical Lens Refraction RenderEffect (Android 13+ AGSL):
 * Bends pixels behind a floating glass lens along its rounded-box bevel normal with
 * subtle RGB chromatic dispersion (inspired by liquidglass.onemorethink.dev GlassLens).
 */
private const val LIQUID_LENS_REFRACT_AGSL = """
uniform shader content;
uniform float2 uSize;
uniform float uRadius;
uniform float uStrength;
uniform float uDispersion;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half4 main(float2 coord) {
    float2 res = max(uSize, float2(4.0, 4.0));
    float2 halfSize = res * 0.5;
    float2 p = coord - halfSize;
    float r = clamp(uRadius, 4.0, min(halfSize.x, halfSize.y));
    float d = sdRoundedBox(p, halfSize, r);
    if (d > 0.0) {
        return content.eval(coord);
    }
    float inward = -d;
    float bevel = clamp(min(res.x, res.y) * 0.34, 6.0, 26.0);
    float edgeFactor = smoothstep(bevel, 0.0, inward);
    float bend = edgeFactor * edgeFactor * uStrength;

    // Approximate SDF normal using radial vector from rounded inner box
    float2 q = max(abs(p) - (halfSize - float2(r)), float2(0.0));
    float2 n = (length(q) > 0.001) ? normalize(q) * sign(p) : normalize(p + float2(0.0001));

    // Slight center magnification + edge refraction + RGB dispersion
    float2 magShift = -p * (0.018 * (1.0 - edgeFactor));
    float2 baseCoord = clamp(coord - n * bend + magShift, float2(0.5), res - float2(0.5));
    float2 dispVec = n * (edgeFactor * uDispersion);

    half4 cR = content.eval(clamp(baseCoord + dispVec, float2(0.5), res - float2(0.5)));
    half4 cG = content.eval(baseCoord);
    half4 cB = content.eval(clamp(baseCoord - dispVec, float2(0.5), res - float2(0.5)));
    return half4(cR.r, cG.g, cB.b, cG.a);
}
"""

/**
 * Applies real AGSL optical lens refraction on Android 13+ (no-op fallback on Android 12 and below).
 */
@Composable
fun Modifier.liquidLensRefract(
    cornerRadiusDp: Dp = 20.dp,
    strengthPx: Float = 7.5f,
    dispersionPx: Float = 1.4f,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val density = LocalDensity.current
    val radiusPx = with(density) { cornerRadiusDp.toPx() }
    val shader = remember { runCatching { RuntimeShader(LIQUID_LENS_REFRACT_AGSL) }.getOrNull() } ?: return this
    return this.graphicsLayer {
        if (size.width > 4f && size.height > 4f) {
            shader.setFloatUniform("uSize", size.width, size.height)
            shader.setFloatUniform("uRadius", radiusPx)
            shader.setFloatUniform("uStrength", strengthPx)
            shader.setFloatUniform("uDispersion", dispersionPx)
            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "content")
                .asComposeRenderEffect()
        }
    }
}

/**
 * Vibrant, luminous ambient mesh behind the entire app so every transparent Liquid Glass
 * pane visibly refracts live color and depth behind it.
 */
@Composable
fun AppAmbientMeshBackdrop(
    atmosphere: ArtworkAtmosphere,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
    isPlaying: Boolean = false,
    audioEnergy: Float = 0f,
) {
    val palette = OnduneColors.current
    val c1 by animateColorAsState(atmosphere.primary, tween(950), label = "appAmb1")
    val c2 by animateColorAsState(atmosphere.accent, tween(950), label = "appAmb2")
    val c3 by animateColorAsState(atmosphere.tertiary, tween(950), label = "appAmb3")
    val c4 by animateColorAsState(atmosphere.secondary, tween(950), label = "appAmb4")

    // Gently drifting orbital mesh phase when music is playing so the backdrop feels truly alive
    var driftPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    driftPhase += dt * 0.22f
                }
                lastNanos = now
            }
        }
    }

    val baseBg = if (palette.isDark) Color(0xFF07090F) else Color(0xFFF2F4F9)
    Box(modifier = modifier.fillMaxSize().background(baseBg)) {
        // Layer 1: Smoothly crossfading, ultra-blurred live album cover atmospheric wash
        if (!coverUrl.isNullOrBlank()) {
            Crossfade(
                targetState = coverUrl,
                animationSpec = tween(900),
                label = "ambientCoverWash",
                modifier = Modifier.fillMaxSize(),
            ) { url ->
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = 1.24f + audioEnergy.coerceIn(0f, 1f) * 0.05f
                            scaleX = s
                            scaleY = s
                        }
                        .blur(radius = 74.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                        .alpha(if (palette.isDark) 0.42f else 0.24f),
                )
            }
        }

        // Layer 2: Drifting album-extracted aurora color mesh reacting subtly to music energy
        Canvas(modifier = Modifier.fillMaxSize()) {
            val energyBoost = audioEnergy.coerceIn(0f, 1f) * 0.14f
            val alphaTop = (if (palette.isDark) 0.64f else 0.42f) + energyBoost
            val alphaMid = (if (palette.isDark) 0.48f else 0.32f) + energyBoost * 0.7f
            val alphaBot = (if (palette.isDark) 0.54f else 0.36f) + energyBoost * 0.6f
            val alphaOrb = (if (palette.isDark) 0.40f else 0.28f) + energyBoost * 0.5f

            val dx1 = 0.08f * sin(driftPhase)
            val dy1 = 0.06f * cos(driftPhase * 0.8f)
            val dx2 = 0.07f * cos(driftPhase * 0.9f)
            val dy2 = 0.08f * sin(driftPhase * 0.7f)

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = alphaTop.coerceAtMost(0.85f)), Color.Transparent),
                    center = Offset(size.width * (0.14f + dx1), size.height * (0.08f + dy1)),
                    radius = size.maxDimension * 0.68f,
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c2.copy(alpha = alphaMid.coerceAtMost(0.75f)), Color.Transparent),
                    center = Offset(size.width * (0.88f + dx2), size.height * (0.26f + dy2)),
                    radius = size.maxDimension * 0.62f,
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c3.copy(alpha = alphaBot.coerceAtMost(0.75f)), Color.Transparent),
                    center = Offset(size.width * (0.20f - dx2), size.height * (0.68f - dy1)),
                    radius = size.maxDimension * 0.66f,
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c4.copy(alpha = alphaOrb.coerceAtMost(0.68f)), Color.Transparent),
                    center = Offset(size.width * (0.84f - dx1), size.height * (0.90f - dy2)),
                    radius = size.maxDimension * 0.58f,
                )
            )
        }

        // Layer 3: Refined readability scrim so typography & glass borders stay razor-crisp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        if (palette.isDark) {
                            listOf(
                                Color(0x38080A12),
                                Color(0x52080A12),
                                Color(0x7806080E),
                            )
                        } else {
                            listOf(
                                Color(0x66F5F7FC),
                                Color(0x88F4F6FB),
                                Color(0xA8F2F4F9),
                            )
                        }
                    )
                )
        )
    }
}

/**
 * True Crystal-Transparent iOS 26 Liquid Glass Surface:
 * - Ultra-clear glass tint (0.06f–0.12f, never milky opaque white!)
 * - Crisp optical Haze backdrop blur (16dp) so scrolling covers & colors visibly shimmer behind glass
 * - Subtle AGSL Fresnel crystal prism rim sheen + razor-thin specular hairline border
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    hazeState: HazeState? = LocalAppHazeState.current,
    darkGlass: Boolean = false,
    accentTint: Color? = null,
    blurRadius: Dp = 16.dp,
    borderWidth: Dp = 0.75.dp,
    pressProgress: Float = 0f,
    cornerRadiusHint: Dp = 20.dp,
    enableLensRefract: Boolean = false,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = OnduneColors.current
    val useDark = darkGlass || palette.isDark
    val density = LocalDensity.current
    val radiusPx = with(density) { cornerRadiusHint.toPx() }

    // Ultra-transparent crystal tint: lets real backdrop & scrolling content clearly shine through!
    val crystalTint = when {
        darkGlass -> Color.White.copy(alpha = 0.06f)
        useDark -> Color(0xFF141826).copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.14f)
    }

    val specularBorder = Brush.linearGradient(
        colors = if (useDark) {
            listOf(
                Color.White.copy(alpha = if (darkGlass) 0.46f else 0.34f),
                Color.White.copy(alpha = 0.06f),
                Color.White.copy(alpha = if (darkGlass) 0.24f else 0.16f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.90f),
                Color.White.copy(alpha = 0.22f),
                Color.Black.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.72f),
            )
        }
    )

    val hazeStyle = HazeStyle(
        backgroundColor = Color.Transparent,
        tints = buildList {
            add(HazeTint(color = crystalTint))
            if (accentTint != null) {
                add(HazeTint(color = accentTint.copy(alpha = if (useDark) 0.16f else 0.12f)))
            }
        },
        blurRadius = blurRadius,
        noiseFactor = 0.025f,
    )

    val crystalShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_GLASS_CRYSTAL_AGSL) }.getOrNull()
        } else null
    }
    val crystalBrush = remember(crystalShader) {
        if (crystalShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ShaderBrush(crystalShader)
        } else null
    }

    val lensModifier = if (enableLensRefract) {
        Modifier.liquidLensRefract(cornerRadiusDp = cornerRadiusHint, strengthPx = 6.5f, dispersionPx = 1.25f)
    } else {
        Modifier
    }

    val surfaceModifier = modifier
        .clip(shape)
        .then(lensModifier)
        .then(
            if (hazeState != null) {
                Modifier.hazeEffect(state = hazeState, style = hazeStyle)
            } else {
                Modifier.background(crystalTint)
            }
        )
        .drawWithContent {
            if (crystalShader != null && crystalBrush != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                crystalShader.setFloatUniform("uResolution", size.width.coerceAtLeast(2f), size.height.coerceAtLeast(2f))
                crystalShader.setFloatUniform("uDark", if (useDark) 1f else 0f)
                crystalShader.setFloatUniform("uRadius", radiusPx)
                crystalShader.setFloatUniform("uPress", pressProgress.coerceIn(0f, 1f))
                drawRect(brush = crystalBrush)
            }
            drawContent()
        }
        .border(width = borderWidth, brush = specularBorder, shape = shape)

    Box(
        modifier = surfaceModifier,
        contentAlignment = contentAlignment,
        content = content,
    )
}

@Composable
fun LiquidGlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    hazeState: HazeState? = LocalAppHazeState.current,
    darkGlass: Boolean = false,
    accentTint: Color? = null,
    pressedScale: Float = 1.045f,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "glassCircleSwell",
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(140),
        label = "glassCircleGlow",
    )
    LiquidGlassSurface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        shape = CircleShape,
        hazeState = hazeState,
        darkGlass = darkGlass,
        accentTint = accentTint,
        blurRadius = 15.dp,
        borderWidth = 0.8.dp,
        pressProgress = pressGlow,
        cornerRadiusHint = size / 2,
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Verb: Press (GlassButton from liquidglass.onemorethink.dev)
 * Standardized height pill button (36dp / 40dp / 48dp) that gently swells & blooms under touch.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
    tinted: Color? = null,
    darkGlass: Boolean = false,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 1.035f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
        label = "glassBtnSwell",
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = tween(140),
        label = "glassBtnGlow",
    )
    val corner = height / 2
    LiquidGlassSurface(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.45f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        shape = RoundedCornerShape(corner),
        darkGlass = darkGlass,
        accentTint = tinted,
        blurRadius = 16.dp,
        borderWidth = 0.85.dp,
        pressProgress = pressGlow,
        cornerRadiusHint = corner,
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * Verb: Travel (GlassTabs from liquidglass.onemorethink.dev)
 * Segmented control whose active selection travels smoothly as a refractive liquid glass lens.
 */
@Composable
fun LiquidGlassTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
    accentColor: Color? = null,
    darkGlass: Boolean = false,
) {
    if (tabs.isEmpty()) return
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    val safeIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    var dragIndex by remember { mutableStateOf<Float?>(null) }
    val targetPos = dragIndex ?: safeIndex.toFloat()
    val animatedIndex by animateFloatAsState(
        targetValue = targetPos,
        animationSpec = spring(dampingRatio = 0.64f, stiffness = 420f),
        label = "glassTabsTravel",
    )
    val travelVelocity = abs(animatedIndex - targetPos).coerceIn(0f, 1.2f)
    val pillRadius = height / 2

    LiquidGlassSurface(
        modifier = modifier.height(height),
        shape = RoundedCornerShape(pillRadius),
        darkGlass = darkGlass,
        blurRadius = 18.dp,
        borderWidth = 0.8.dp,
        cornerRadiusHint = pillRadius,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .pointerInput(tabs.size, safeIndex) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val frac = ((offset.x / size.width.coerceAtLeast(1)) * tabs.size - 0.5f)
                                .coerceIn(0f, tabs.lastIndex.toFloat())
                            dragIndex = frac
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = ((change.position.x / size.width.coerceAtLeast(1)) * tabs.size - 0.5f)
                                .coerceIn(0f, tabs.lastIndex.toFloat())
                            val prevSnap = dragIndex?.roundToInt()
                            dragIndex = frac
                            val nextSnap = frac.roundToInt().coerceIn(0, tabs.lastIndex)
                            if (prevSnap != null && nextSnap != prevSnap) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            val snapped = (dragIndex ?: safeIndex.toFloat()).roundToInt().coerceIn(0, tabs.lastIndex)
                            dragIndex = null
                            if (snapped != safeIndex) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(snapped)
                            }
                        },
                        onDragCancel = { dragIndex = null },
                    )
                },
        ) {
            val count = tabs.size
            val slotWidth = maxWidth / count
            val density = LocalDensity.current
            val slotPx = with(density) { slotWidth.toPx() }
            val lensOffsetX = (animatedIndex * slotPx).roundToInt()
            val lensHeight = maxHeight
            val stretchFactor = if (dragIndex != null) 0.10f else (travelVelocity * 0.14f)

            // Traveling refractive optical glass lens (ScreenBench Lens Segment + squash & stretch)
            Box(
                modifier = Modifier
                    .offset { IntOffset(lensOffsetX, 0) }
                    .width(slotWidth)
                    .height(lensHeight)
                    .graphicsLayer {
                        scaleX = 1f + stretchFactor
                        scaleY = 1f - stretchFactor * 0.45f
                    }
                    .liquidLensRefract(cornerRadiusDp = pillRadius, strengthPx = 5.5f, dispersionPx = 1.2f)
                    .clip(RoundedCornerShape(pillRadius))
                    .background(
                        Brush.verticalGradient(
                            if (darkGlass || palette.isDark) {
                                listOf(
                                    Color.White.copy(alpha = 0.28f),
                                    (accentColor ?: palette.accent).copy(alpha = 0.12f),
                                    Color.White.copy(alpha = 0.10f),
                                )
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.94f),
                                    Color.White.copy(alpha = 0.72f),
                                )
                            }
                        )
                    )
                    .border(
                        width = 0.95.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = if (darkGlass || palette.isDark) 0.62f else 0.98f),
                                (accentColor ?: palette.accent).copy(alpha = 0.34f),
                                Color.White.copy(alpha = if (darkGlass || palette.isDark) 0.28f else 0.76f),
                            )
                        ),
                        shape = RoundedCornerShape(pillRadius),
                    ),
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { idx, label ->
                    val selected = idx == safeIndex
                    val textColor by animateColorAsState(
                        targetValue = when {
                            selected && darkGlass -> Color.White
                            selected -> palette.textPrimary
                            darkGlass -> Color.White.copy(alpha = 0.64f)
                            else -> palette.textSecondary
                        },
                        animationSpec = tween(180),
                        label = "glassTabLabelColor",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(pillRadius))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (idx != safeIndex) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(idx)
                                    }
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.5.sp,
                            ),
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Verb: Share (GlassButtonGroup from liquidglass.onemorethink.dev)
 * Groups related controls inside one shared refractive glass body with hairline dividers.
 */
@Composable
fun LiquidGlassButtonGroup(
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    darkGlass: Boolean = false,
    accentTint: Color? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val radius = height / 2
    LiquidGlassSurface(
        modifier = modifier.height(height),
        shape = RoundedCornerShape(radius),
        darkGlass = darkGlass,
        accentTint = accentTint,
        blurRadius = 18.dp,
        borderWidth = 0.85.dp,
        cornerRadiusHint = radius,
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
            content = content,
        )
    }
}

@Composable
fun LiquidGlassGroupSeparator(
    darkGlass: Boolean = false,
) {
    val palette = OnduneColors.current
    Box(
        modifier = Modifier
            .width(0.8.dp)
            .height(20.dp)
            .background(
                if (darkGlass || palette.isDark) Color.White.copy(alpha = 0.16f)
                else Color.Black.copy(alpha = 0.10f)
            ),
    )
}

/**
 * Verb: Slide (RangeSlider from liquidglass.onemorethink.dev)
 * Interactive seek bar whose glass thumb morphs into an elongated refractive crystal lens when dragged.
 */
@Composable
fun LiquidGlassRangeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White,
    trackColor: Color = Color.White.copy(alpha = 0.24f),
    enabled: Boolean = true,
) {
    val clamped = value.coerceIn(0f, 1f)
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(clamped) }
    val displayFraction = if (dragging) dragFraction else clamped
    val haptic = LocalHapticFeedback.current

    val thumbWidth by animateDpAsState(
        targetValue = if (dragging) 36.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.64f, stiffness = 420f),
        label = "glassSliderThumbW",
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (dragging) 22.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.64f, stiffness = 420f),
        label = "glassSliderThumbH",
    )
    val trackHeight by animateDpAsState(
        targetValue = if (dragging) 7.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 440f),
        label = "glassSliderTrackH",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onValueChange(frac)
                    onValueChangeFinished()
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onValueChange(dragFraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onValueChange(dragFraction)
                    },
                    onDragEnd = {
                        dragging = false
                        onValueChangeFinished()
                    },
                    onDragCancel = {
                        dragging = false
                        onValueChangeFinished()
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val trackHeightPx = with(density) { trackHeight.toPx() }
        val thumbWidthPx = with(density) { thumbWidth.toPx() }
        val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val usableWidth = (totalWidthPx - thumbWidthPx).coerceAtLeast(1f)
        val thumbOffsetX = (displayFraction * usableWidth).roundToInt()

        Canvas(modifier = Modifier.fillMaxWidth().height(trackHeight)) {
            val cr = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
            drawRoundRect(color = trackColor, cornerRadius = cr, size = size)
            val activeW = (size.width * displayFraction).coerceAtLeast(trackHeightPx)
            drawRoundRect(
                color = activeColor,
                cornerRadius = cr,
                size = Size(activeW, size.height),
            )
        }

        // Optical Refractive Glass Lens Thumb
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetX, 0) }
                .width(thumbWidth)
                .height(thumbHeight)
                .clip(RoundedCornerShape(thumbHeight / 2))
                .background(
                    Brush.verticalGradient(
                        if (dragging) {
                            listOf(
                                Color.White.copy(alpha = 0.56f),
                                Color.White.copy(alpha = 0.16f),
                                activeColor.copy(alpha = 0.34f),
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.96f),
                                Color.White.copy(alpha = 0.84f),
                            )
                        }
                    )
                )
                .border(
                    width = if (dragging) 1.2.dp else 0.75.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.96f),
                            Color(0xFF93C5FD).copy(alpha = if (dragging) 0.55f else 0.18f),
                            Color(0xFFF9A8D4).copy(alpha = if (dragging) 0.50f else 0.15f),
                            Color.White.copy(alpha = 0.85f),
                        )
                    ),
                    shape = RoundedCornerShape(thumbHeight / 2),
                ),
        )
    }
}

/**
 * Verb: Arrive (GlassToaster from liquidglass.onemorethink.dev)
 * Floating top refractive glass pill notification with swipe-up dismiss.
 */
@Composable
fun LiquidGlassToaster(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    var dragOffsetY by remember(message) { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
        ) { -it - 40 } + fadeIn(tween(180)),
        exit = slideOutVertically(tween(200)) { -it - 40 } + fadeOut(tween(160)),
        modifier = modifier,
    ) {
        val text = message.orEmpty()
        LiquidGlassSurface(
            shape = CircleShape,
            darkGlass = true,
            blurRadius = 22.dp,
            borderWidth = 0.9.dp,
            cornerRadiusHint = 22.dp,
            enableLensRefract = true,
            modifier = Modifier
                .offset { IntOffset(0, dragOffsetY.roundToInt().coerceAtMost(14)) }
                .pointerInput(text) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, dragAmount ->
                            dragOffsetY = (dragOffsetY + dragAmount).coerceAtMost(16f)
                            if (dragOffsetY < -36f) {
                                onDismiss()
                            }
                        },
                        onDragEnd = {
                            if (dragOffsetY < -20f) onDismiss() else dragOffsetY = 0f
                        },
                    )
                },
        ) {
            Row(
                modifier = Modifier
                    .background(Color(0xB80E1220))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
