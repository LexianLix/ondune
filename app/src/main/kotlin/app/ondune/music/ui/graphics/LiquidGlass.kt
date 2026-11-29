package app.ondune.music.ui.graphics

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * Shared Backdrop HazeState supplied by OnduneApp's living ambient mesh canvas,
 * enabling crisp iOS 26 Liquid Glass refraction on every screen without RenderNode glitches.
 */
val LocalAppHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Living pastel / obsidian ambient mesh canvas behind the entire app so every Liquid Glass
 * card, pill, and floating dock has real luminous depth to refract.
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
            .background(palette.background)
    ) {
        val alphaTop = if (palette.isDark) 0.34f else 0.18f
        val alphaMid = if (palette.isDark) 0.22f else 0.12f
        val alphaBot = if (palette.isDark) 0.24f else 0.13f

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = alphaTop), Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * 0.08f),
                radius = size.maxDimension * 0.65f,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = alphaMid), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.26f),
                radius = size.maxDimension * 0.58f,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c3.copy(alpha = alphaBot), Color.Transparent),
                center = Offset(size.width * 0.30f, size.height * 0.82f),
                radius = size.maxDimension * 0.62f,
            )
        )
    }
}

/**
 * Authentic iOS 26 Liquid Glass surface:
 * 1. Real Haze optical backdrop blur (when hazeState is provided)
 * 2. Translucent frosted glass fill with top-down sheen
 * 3. Asymmetric diagonal specular bevel rim (bright top-left light catch -> soft bottom-right bounce)
 * Never uses Modifier.shadow() over translucent fills, eliminating muddy inner box artifacts!
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    hazeState: HazeState? = LocalAppHazeState.current,
    darkGlass: Boolean = false,
    accentTint: Color? = null,
    blurRadius: Dp = 26.dp,
    borderWidth: Dp = 1.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = OnduneColors.current
    val useDark = darkGlass || palette.isDark

    val baseFill = if (useDark) {
        Color(0xFF1A1D29).copy(alpha = if (darkGlass) 0.34f else 0.56f)
    } else {
        Color.White.copy(alpha = 0.68f)
    }
    val sheenTop = if (useDark) Color.White.copy(alpha = if (darkGlass) 0.20f else 0.12f) else Color.White.copy(alpha = 0.78f)
    val sheenBottom = if (useDark) Color.White.copy(alpha = 0.03f) else Color.White.copy(alpha = 0.28f)

    val specularBorder = Brush.linearGradient(
        colors = if (useDark) {
            listOf(
                Color.White.copy(alpha = if (darkGlass) 0.52f else 0.34f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = if (darkGlass) 0.24f else 0.16f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.96f),
                Color.Black.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.72f),
            )
        }
    )

    val hazeStyle = HazeStyle(
        backgroundColor = if (useDark) Color(0xFF0E1018) else Color(0xFFF6F7FA),
        tints = listOf(
            HazeTint(
                color = accentTint?.copy(alpha = if (useDark) 0.14f else 0.08f) ?: baseFill
            )
        ),
        blurRadius = blurRadius,
        noiseFactor = 0.06f,
    )

    val surfaceModifier = modifier
        .clip(shape)
        .then(
            if (hazeState != null) {
                Modifier.hazeEffect(state = hazeState, style = hazeStyle)
            } else {
                Modifier.background(baseFill)
            }
        )
        .background(
            Brush.verticalGradient(
                colors = listOf(
                    sheenTop,
                    accentTint?.copy(alpha = if (useDark) 0.10f else 0.06f) ?: Color.Transparent,
                    sheenBottom,
                )
            )
        )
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
