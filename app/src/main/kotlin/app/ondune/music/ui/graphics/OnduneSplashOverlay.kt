package app.ondune.music.ui.graphics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ondune.music.R
import app.ondune.music.ui.theme.AppIconStyle
import app.ondune.music.ui.theme.OnduneColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Airy, minimalist MusicOne-inspired launch splash animation:
 * Concentric liquid-glass acoustic ripples bloom outward while the Ondune emblem springs into focus,
 * followed by a crisp typographic reveal and silky dissolve into Home.
 */
@Composable
fun OnduneSplashOverlay(
    iconStyle: AppIconStyle,
    onFinished: () -> Unit,
) {
    val palette = OnduneColors.current
    val logoScale = remember { Animatable(0.72f) }
    val logoAlpha = remember { Animatable(0f) }
    val rippleProgress = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textShiftY = remember { Animatable(24f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                1f,
                spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow),
            )
        }
        launch {
            rippleProgress.animateTo(1f, tween(920, easing = FastOutSlowInEasing))
        }
        delay(180)
        launch { textAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        launch { textShiftY.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 360f)) }

        delay(740)
        launch { exitScale.animateTo(1.06f, tween(340, easing = FastOutSlowInEasing)) }
        exitAlpha.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
        onFinished()
    }

    val iconRes = when (iconStyle) {
        AppIconStyle.AURORA -> R.drawable.ic_ondune_aurora_art
        AppIconStyle.OBSIDIAN -> R.drawable.ic_ondune_obsidian_art
        AppIconStyle.OPAL -> R.drawable.ic_ondune_opal_art
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(if (palette.isDark) Color(0xFF07080D) else Color(0xFFF6F7FB)),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle ambient bloom & concentric acoustic ripples
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.44f)
            val maxR = size.minDimension * 0.68f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = if (palette.isDark) 0.24f else 0.14f),
                        Color(0xFF38BDF8).copy(alpha = if (palette.isDark) 0.10f else 0.06f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxR * (0.65f + 0.35f * rippleProgress.value),
                ),
                center = center,
                radius = maxR,
            )

            // Three concentric liquid glass acoustic ripples
            listOf(0.0f, 0.22f, 0.44f).forEach { delayFrac ->
                val p = ((rippleProgress.value - delayFrac) / (1f - delayFrac)).coerceIn(0f, 1f)
                if (p > 0.01f) {
                    val r = 56.dp.toPx() + maxR * 0.72f * p
                    val ringAlpha = (1f - p) * (if (palette.isDark) 0.34f else 0.24f)
                    drawCircle(
                        color = (if (palette.isDark) Color.White else palette.accent).copy(alpha = ringAlpha),
                        radius = r,
                        center = center,
                        style = Stroke(width = (1.6f * (1f - p * 0.6f)).dp.toPx()),
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer { translationY = -36f },
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        alpha = logoAlpha.value
                    }
                    .shadow(22.dp, RoundedCornerShape(28.dp), ambientColor = palette.accent.copy(alpha = 0.45f))
                    .clip(RoundedCornerShape(28.dp))
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.85f),
                                Color.White.copy(alpha = 0.15f),
                                Color.White.copy(alpha = 0.55f),
                            )
                        ),
                        shape = RoundedCornerShape(28.dp),
                    ),
            ) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = "Ondune",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(Modifier.height(22.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textShiftY.value
                },
            ) {
                Text(
                    text = "ONDUNE",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 5.5.sp,
                        fontSize = 24.sp,
                    ),
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "音 潋 · 听见光影流动",
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 2.4.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = palette.textSecondary,
                )
            }
        }
    }
}
