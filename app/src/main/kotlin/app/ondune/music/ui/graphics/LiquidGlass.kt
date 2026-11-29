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
 * enabling ultra-clear iOS 26 Transparent Liquid Glass refraction on every screen.
 */
val LocalAppHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Android 13+ AGSL shader that paints subtle optical Fresnel edge sheen & chromatic
 * prism dispersion along the rim while keeping the interior crystal-transparent!
 */
private const val LIQUID_GLASS_CRYSTAL_AGSL = """
uniform float2 uResolution;
uniform float uDark;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uResolution, float2(1.0, 1.0));
    float edgeX = min(uv.x, 1.0 - uv.x);
    float edgeY = min(uv.y, 1.0 - uv.y);
    float edge = min(edgeX, edgeY);
    float rim = smoothstep(0.11, 0.0, edge);

    float topLeftCatch = pow(max(0.0, 1.0 - length(uv * float2(1.3, 1.8))), 2.6);
    half3 prism = mix(
        half3(0.72, 0.94, 1.0),
        half3(0.96, 0.82, 1.0),
        half(clamp(uv.x * 0.6 + uv.y * 0.4, 0.0, 1.0))
    );

    float strength = mix(0.14, 0.12, uDark);
    float alpha = (rim * 0.36 + topLeftCatch * 0.16) * strength;
    half3 color = mix(half3(1.0), prism, half(rim * 0.65));
    return half4(color * half(alpha), half(alpha));
}
"""

/**
 * Vibrant, luminous ambient mesh behind the entire app so every transparent Liquid Glass
 * pane visibly refracts live color and depth behind it.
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
            .background(if (palette.isDark) Color(0xFF06070C) else Color(0xFFEEF1F8))
    ) {
        val alphaTop = if (palette.isDark) 0.50f else 0.34f
        val alphaMid = if (palette.isDark) 0.36f else 0.24f
        val alphaBot = if (palette.isDark) 0.42f else 0.28f
        val alphaOrb = if (palette.isDark) 0.30f else 0.22f

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = alphaTop), Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * 0.06f),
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
                center = Offset(size.width * 0.18f, size.height * 0.68f),
                radius = size.maxDimension * 0.60f,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = alphaOrb), Color.Transparent),
                center = Offset(size.width * 0.84f, size.height * 0.92f),
                radius = size.maxDimension * 0.54f,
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
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = OnduneColors.current
    val useDark = darkGlass || palette.isDark

    // Ultra-transparent crystal tint: lets real backdrop & scrolling content clearly shine through!
    val crystalTint = when {
        darkGlass -> Color.White.copy(alpha = 0.06f)
        useDark -> Color(0xFF141826).copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.12f)
    }

    val specularBorder = Brush.linearGradient(
        colors = if (useDark) {
            listOf(
                Color.White.copy(alpha = if (darkGlass) 0.42f else 0.30f),
                Color.White.copy(alpha = 0.05f),
                Color.White.copy(alpha = if (darkGlass) 0.20f else 0.14f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.86f),
                Color.White.copy(alpha = 0.18f),
                Color.Black.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.66f),
            )
        }
    )

    val hazeStyle = HazeStyle(
        backgroundColor = Color.Transparent,
        tints = buildList {
            add(HazeTint(color = crystalTint))
            if (accentTint != null) {
                add(HazeTint(color = accentTint.copy(alpha = if (useDark) 0.08f else 0.05f)))
            }
        },
        blurRadius = blurRadius,
        noiseFactor = 0.03f,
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
        blurRadius = 15.dp,
        borderWidth = 0.75.dp,
        contentAlignment = Alignment.Center,
        content = content,
    )
}
