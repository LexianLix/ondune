package app.ondune.music.ui.graphics

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Shared Backdrop HazeState supplied by OnduneApp's living vibrant mesh canvas,
 * enabling crystal-clear iOS 26 Transparent Liquid Glass refraction on every screen.
 */
val LocalAppHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Android 13+ AGSL shader that paints subtle optical Fresnel edge sheen & chromatic
 * crystal prism dispersion inside a transparent Liquid Glass pane.
 */
private const val LIQUID_GLASS_CRYSTAL_AGSL = """
uniform float2 uResolution;
uniform float uDark;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uResolution, float2(1.0, 1.0));
    // Distance to nearest border for curved Fresnel lens edge brightening
    float edgeX = min(uv.x, 1.0 - uv.x);
    float edgeY = min(uv.y, 1.0 - uv.y);
    float edge = min(edgeX, edgeY);
    float rim = smoothstep(0.16, 0.0, edge);

    // Top-left specular lens catch + bottom-right soft bounce
    float topLeftCatch = pow(max(0.0, 1.0 - length(uv * float2(1.2, 1.6))), 2.2);
    float botRightBounce = pow(max(0.0, 1.0 - length((1.0 - uv) * float2(1.3, 1.8))), 2.8);

    // Subtle prism chromatic dispersion along the outer liquid rim (cyan <-> violet <-> white)
    half3 prism = mix(
        half3(0.76, 0.94, 1.0),
        half3(0.95, 0.84, 1.0),
        half(clamp(uv.x * 0.65 + uv.y * 0.35, 0.0, 1.0))
    );

    float strength = mix(0.22, 0.16, uDark);
    float alpha = (rim * 0.30 + topLeftCatch * 0.24 + botRightBounce * 0.12) * strength;
    half3 color = mix(half3(1.0), prism, half(rim * 0.55));
    return half4(color * half(alpha), half(alpha));
}
"""

/**
 * Rich, luminous pastel / deep-obsidian ambient mesh behind the entire app so every
 * transparent Liquid Glass card, pill, and dock visibly refracts live color behind it.
 */
@Composable
fun AppAmbientMeshBackdrop(
    atmosphere: ArtworkAtmosphere,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    val c1 by animateColorAsState(atmosphere.primary, tween(1100), label = "appAmb1")
    val c2 by animateColorAsState(atmosphere.accent, tween(1100), label = "appAmb2")
    val c3 by animateColorAsState(atmosphere.tertiary, tween(1100), label = "appAmb3")

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(if (palette.isDark) Color(0xFF07080D) else Color(0xFFF3F5FA))
    ) {
        val alphaTop = if (palette.isDark) 0.44f else 0.28f
        val alphaMid = if (palette.isDark) 0.32f else 0.20f
        val alphaBot = if (palette.isDark) 0.36f else 0.22f
        val alphaOrb = if (palette.isDark) 0.24f else 0.16f

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = alphaTop), Color.Transparent),
                center = Offset(size.width * 0.14f, size.height * 0.06f),
                radius = size.maxDimension * 0.62f,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = alphaMid), Color.Transparent),
                center = Offset(size.width * 0.90f, size.height * 0.24f),
                radius = size.maxDimension * 0.56f,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c3.copy(alpha = alphaBot), Color.Transparent),
                center = Offset(size.width * 0.20f, size.height * 0.68f),
                radius = size.maxDimension * 0.60f,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = alphaOrb), Color.Transparent),
                center = Offset(size.width * 0.82f, size.height * 0.90f),
                radius = size.maxDimension * 0.52f,
            )
        )
    }
}

/**
 * True Transparent iOS 26 Liquid Glass Surface:
 * - High optical transparency (never milky opaque white!)
 * - Real Haze backdrop blur refracting underlying colors & scrolling artwork
 * - Android 13–15 AGSL Fresnel crystal prism sheen overlay
 * - Razor-sharp asymmetric specular bevel border
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    hazeState: HazeState? = LocalAppHazeState.current,
    darkGlass: Boolean = false,
    accentTint: Color? = null,
    blurRadius: Dp = 24.dp,
    borderWidth: Dp = 0.9.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = OnduneColors.current
    val useDark = darkGlass || palette.isDark

    // True transparent crystal tints (ultra-low opacity so underlying visuals genuinely shine through!)
    val crystalTint = when {
        darkGlass -> Color.White.copy(alpha = 0.10f)
        useDark -> Color(0xFF141724).copy(alpha = 0.28f)
        else -> Color.White.copy(alpha = 0.24f)
    }

    val specularBorder = Brush.linearGradient(
        colors = if (useDark) {
            listOf(
                Color.White.copy(alpha = if (darkGlass) 0.58f else 0.38f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = if (darkGlass) 0.30f else 0.20f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.95f),
                Color.White.copy(alpha = 0.26f),
                Color.Black.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.80f),
            )
        }
    )

    val hazeStyle = HazeStyle(
        backgroundColor = if (useDark) Color(0xFF0A0C14) else Color(0xFFF2F4F9),
        tints = buildList {
            add(HazeTint(color = crystalTint))
            if (accentTint != null) {
                add(HazeTint(color = accentTint.copy(alpha = if (useDark) 0.12f else 0.07f)))
            }
        },
        blurRadius = blurRadius,
        noiseFactor = 0.05f,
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

    val surfaceModifier = modifier
        .clip(shape)
        .then(
            if (hazeState != null) {
                Modifier.hazeEffect(state = hazeState, style = hazeStyle)
            } else {
                Modifier.background(crystalTint)
            }
        )
        .drawWithContent {
            if (crystalShader != null && crystalBrush != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                crystalShader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                crystalShader.setFloatUniform("uDark", if (useDark) 1f else 0f)
                drawRect(brush = crystalBrush)
            } else {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (useDark) 0.12f else 0.36f),
                            Color.Transparent,
                            Color.White.copy(alpha = if (useDark) 0.04f else 0.12f),
                        )
                    )
                )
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
    pressedScale: Float = 0.88f,
    content: @Composable BoxScope.() -> Unit,
) {
    LiquidGlassSurface(
        modifier = modifier
            .size(size)
            .applePressable(pressedScale = pressedScale, onClick = onClick),
        shape = CircleShape,
        hazeState = hazeState,
        darkGlass = darkGlass,
        blurRadius = 22.dp,
        borderWidth = 0.9.dp,
        contentAlignment = Alignment.Center,
        content = content,
    )
}
