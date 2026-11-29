package app.ondune.music.ui.graphics

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import app.ondune.music.ui.theme.MotionQuality
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class ArtworkAtmosphere(
    val primary: Color = Color(0xFF9F1D48),
    val secondary: Color = Color(0xFF2B1C54),
    val tertiary: Color = Color(0xFF193556),
    val accent: Color = Color(0xFFE0526F),
)

private val atmosphereCache: MutableMap<String, ArtworkAtmosphere> = Collections.synchronizedMap(
    object : LinkedHashMap<String, ArtworkAtmosphere>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArtworkAtmosphere>?): Boolean = size > 48
    }
)

private fun Color.adjustForBackdrop(targetLuminanceMax: Float = 0.34f, targetLuminanceMin: Float = 0.08f): Color {
    val lum = luminance()
    return when {
        lum > targetLuminanceMax -> Color(
            red = (red * 0.62f).coerceIn(0f, 1f),
            green = (green * 0.62f).coerceIn(0f, 1f),
            blue = (blue * 0.62f).coerceIn(0f, 1f),
            alpha = 1f,
        )
        lum < targetLuminanceMin -> Color(
            red = (red + 0.12f).coerceIn(0f, 1f),
            green = (green + 0.10f).coerceIn(0f, 1f),
            blue = (blue + 0.16f).coerceIn(0f, 1f),
            alpha = 1f,
        )
        else -> this
    }
}

private suspend fun extractAtmosphere(context: Context, coverUrl: String?): ArtworkAtmosphere {
    if (coverUrl.isNullOrBlank()) return ArtworkAtmosphere()
    atmosphereCache[coverUrl]?.let { return it }
    return withContext(Dispatchers.Default) {
        runCatching {
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(coverUrl)
                .size(128)
                .allowHardware(false)
                .build()
            val result = loader.execute(request) as? SuccessResult ?: return@runCatching ArtworkAtmosphere()
            val bitmap: Bitmap = result.image.toBitmap()
            val palette = Palette.from(bitmap).maximumColorCount(12).generate()
            val vibrant = palette.vibrantSwatch?.rgb?.let(::Color)
            val darkVibrant = palette.darkVibrantSwatch?.rgb?.let(::Color)
            val muted = palette.mutedSwatch?.rgb?.let(::Color)
            val darkMuted = palette.darkMutedSwatch?.rgb?.let(::Color)
            val lightVibrant = palette.lightVibrantSwatch?.rgb?.let(::Color)
            val dominant = palette.dominantSwatch?.rgb?.let(::Color)

            val c1 = (darkVibrant ?: vibrant ?: dominant ?: Color(0xFF8C1D40)).adjustForBackdrop(0.36f, 0.10f)
            val c2 = (darkMuted ?: muted ?: Color(0xFF1F163C)).adjustForBackdrop(0.24f, 0.06f)
            val c3 = (vibrant ?: lightVibrant ?: dominant ?: Color(0xFF28436A)).adjustForBackdrop(0.40f, 0.11f)
            val c4 = (lightVibrant ?: vibrant ?: Color(0xFFE14E6E)).adjustForBackdrop(0.48f, 0.16f)

            ArtworkAtmosphere(c1, c2, c3, c4).also { atmosphereCache[coverUrl] = it }
        }.getOrElse { ArtworkAtmosphere() }
    }
}

@Composable
fun rememberArtworkAtmosphere(coverUrl: String?): State<ArtworkAtmosphere> {
    val context = LocalContext.current.applicationContext
    val state = remember { mutableStateOf(coverUrl?.let { atmosphereCache[it] } ?: ArtworkAtmosphere()) }
    LaunchedEffect(coverUrl) {
        state.value = extractAtmosphere(context, coverUrl)
    }
    return state
}

private const val FLUID_AURORA_AGSL = """
uniform float2 uResolution;
uniform float uTime;
uniform half4 uColor1;
uniform half4 uColor2;
uniform half4 uColor3;
uniform half4 uColor4;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uResolution, float2(1.0, 1.0));
    float t = uTime * 0.24;

    // Gentle organic domain warp reminiscent of Apple Music liquid mesh
    float2 p = uv;
    p.x += 0.14 * sin(uv.y * 3.1 + t * 1.15) + 0.08 * cos(uv.x * 2.4 - t * 0.72);
    p.y += 0.14 * cos(uv.x * 2.9 - t * 0.95) + 0.08 * sin(uv.y * 2.7 + t * 0.85);

    float2 c1Pos = float2(0.26 + 0.22 * sin(t * 0.9), 0.24 + 0.18 * cos(t * 0.75));
    float2 c2Pos = float2(0.76 + 0.18 * cos(t * 0.82), 0.78 + 0.16 * sin(t * 0.68));
    float2 c3Pos = float2(0.78 + 0.20 * sin(t * 0.63 + 1.4), 0.28 + 0.22 * cos(t * 0.92));
    float2 c4Pos = float2(0.24 + 0.22 * cos(t * 0.71 + 2.1), 0.76 + 0.18 * sin(t * 0.84));

    float w1 = exp(-3.0 * dot(p - c1Pos, p - c1Pos));
    float w2 = exp(-2.7 * dot(p - c2Pos, p - c2Pos));
    float w3 = exp(-3.1 * dot(p - c3Pos, p - c3Pos));
    float w4 = exp(-3.3 * dot(p - c4Pos, p - c4Pos));
    float sum = w1 + w2 + w3 + w4 + 0.001;

    half3 col = (uColor1.rgb * half(w1) + uColor2.rgb * half(w2) + uColor3.rgb * half(w3) + uColor4.rgb * half(w4)) / half(sum);

    // Subtle deep velvet depth gradient for crisp white text legibility
    float vignette = smoothstep(1.35, 0.15, length((uv - 0.5) * float2(1.0, 0.85)));
    col *= half(0.56 + 0.44 * vignette);

    // Subtle dithering to eliminate OLED banding
    float grain = (hash21(fragCoord + fract(uTime) * 17.0) - 0.5) * 0.014;
    col = clamp(col + half3(grain), half3(0.03), half3(0.88));
    return half4(col, 1.0);
}
"""

@Composable
fun FluidAuroraBackground(
    atmosphere: ArtworkAtmosphere,
    isPlaying: Boolean,
    motionQuality: MotionQuality,
    modifier: Modifier = Modifier,
) {
    val c1 by animateColorAsState(atmosphere.primary, tween(950), label = "auroraC1")
    val c2 by animateColorAsState(atmosphere.secondary, tween(950), label = "auroraC2")
    val c3 by animateColorAsState(atmosphere.tertiary, tween(950), label = "auroraC3")
    val c4 by animateColorAsState(atmosphere.accent, tween(950), label = "auroraC4")

    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying, motionQuality) {
        val speed = when {
            motionQuality == MotionQuality.BALANCED && !isPlaying -> 0.12f
            motionQuality == MotionQuality.BALANCED -> 0.45f
            isPlaying -> 1.0f
            else -> 0.30f
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameTime ->
                if (lastNanos != 0L) {
                    val deltaSec = ((frameTime - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    time += deltaSec * speed
                }
                lastNanos = frameTime
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslFluidMeshCanvas(c1, c2, c3, c4, time, modifier)
    } else {
        FallbackFluidMeshCanvas(c1, c2, c3, c4, time, modifier)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslFluidMeshCanvas(
    c1: Color,
    c2: Color,
    c3: Color,
    c4: Color,
    time: Float,
    modifier: Modifier,
) {
    val shader = remember { RuntimeShader(FLUID_AURORA_AGSL) }
    val brush = remember(shader) { ShaderBrush(shader) }
    Canvas(modifier = modifier.fillMaxSize()) {
        shader.setFloatUniform("uResolution", size.width, size.height)
        shader.setFloatUniform("uTime", time)
        shader.setFloatUniform("uColor1", c1.red, c1.green, c1.blue, 1f)
        shader.setFloatUniform("uColor2", c2.red, c2.green, c2.blue, 1f)
        shader.setFloatUniform("uColor3", c3.red, c3.green, c3.blue, 1f)
        shader.setFloatUniform("uColor4", c4.red, c4.green, c4.blue, 1f)
        drawRect(brush = brush)
    }
}

@Composable
private fun FallbackFluidMeshCanvas(
    c1: Color,
    c2: Color,
    c3: Color,
    c4: Color,
    time: Float,
    modifier: Modifier,
) {
    Box(modifier = modifier.fillMaxSize().background(Color(0xFF0A0A10))) {
        Canvas(Modifier.fillMaxSize()) {
            val t = time * 0.25f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(size.width * (0.28f + 0.18f * sin(t)), size.height * (0.25f + 0.15f * cos(t))),
                    radius = size.maxDimension * 0.8f,
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c3.copy(alpha = 0.75f), Color.Transparent),
                    center = Offset(size.width * (0.78f + 0.16f * cos(t * 0.8f)), size.height * (0.30f + 0.18f * sin(t))),
                    radius = size.maxDimension * 0.78f,
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c4.copy(alpha = 0.65f), c2.copy(alpha = 0.85f)),
                    center = Offset(size.width * (0.35f + 0.2f * cos(t * 0.7f)), size.height * (0.80f + 0.12f * sin(t))),
                    radius = size.maxDimension * 0.9f,
                )
            )
        }
    }
}
