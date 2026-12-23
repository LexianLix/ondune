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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.palette.graphics.Palette
import app.ondune.music.ui.theme.MotionQuality
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Collections
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class ArtworkAtmosphere(
    val primary: Color = Color(0xFF285E7A),
    val secondary: Color = Color(0xFF14243A),
    val tertiary: Color = Color(0xFF45306B),
    val accent: Color = Color(0xFF4E8CA6),
)

private val atmosphereCache: MutableMap<String, ArtworkAtmosphere> = Collections.synchronizedMap(
    object : LinkedHashMap<String, ArtworkAtmosphere>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArtworkAtmosphere>?): Boolean = size > 48
    }
)

private fun Color.tuneForLiquidBackdrop(maxLum: Float, minLum: Float): Color {
    val lum = luminance()
    // Preserve vivid hue saturation instead of crushing bright album art to dull grey!
    return when {
        lum > maxLum -> Color(
            red = (red * 0.80f).coerceIn(0f, 1f),
            green = (green * 0.80f).coerceIn(0f, 1f),
            blue = (blue * 0.80f).coerceIn(0f, 1f),
            alpha = 1f,
        )
        lum < minLum -> Color(
            red = (red + 0.16f).coerceIn(0f, 1f),
            green = (green + 0.14f).coerceIn(0f, 1f),
            blue = (blue + 0.20f).coerceIn(0f, 1f),
            alpha = 1f,
        )
        else -> this
    }
}

private fun Color.saturationScore(): Float {
    val maxC = maxOf(red, green, blue)
    val minC = minOf(red, green, blue)
    return if (maxC <= 0.001f) 0f else (maxC - minC) / maxC
}

private suspend fun extractAtmosphere(context: Context, coverUrl: String?): ArtworkAtmosphere {
    if (coverUrl.isNullOrBlank()) return ArtworkAtmosphere()
    atmosphereCache[coverUrl]?.let { return it }
    return withContext(Dispatchers.Default) {
        runCatching {
            val loader = SingletonImageLoader.get(context)
            val normalizedUrl = if (coverUrl.startsWith("http://")) {
                "https://" + coverUrl.removePrefix("http://")
            } else coverUrl
            val request = ImageRequest.Builder(context)
                .data(normalizedUrl)
                .size(160)
                .allowHardware(false)
                .build()
            val result = loader.execute(request) as? SuccessResult ?: return@runCatching ArtworkAtmosphere()
            val bitmap: Bitmap = result.image.toBitmap()
            val palette = Palette.from(bitmap).maximumColorCount(24).generate()
            val vibrant = palette.vibrantSwatch?.rgb?.let(::Color)
            val darkVibrant = palette.darkVibrantSwatch?.rgb?.let(::Color)
            val muted = palette.mutedSwatch?.rgb?.let(::Color)
            val darkMuted = palette.darkMutedSwatch?.rgb?.let(::Color)
            val lightVibrant = palette.lightVibrantSwatch?.rgb?.let(::Color)
            val dominant = palette.dominantSwatch?.rgb?.let(::Color)
            val richest = palette.swatches
                .map { Color(it.rgb) }
                .maxByOrNull { it.saturationScore() }

            val c1 = (vibrant ?: richest ?: darkVibrant ?: dominant ?: Color(0xFF285E7A)).tuneForLiquidBackdrop(0.62f, 0.16f)
            val c2 = (darkVibrant ?: darkMuted ?: dominant ?: Color(0xFF132033)).tuneForLiquidBackdrop(0.36f, 0.10f)
            val c3 = (lightVibrant ?: muted ?: richest ?: dominant ?: Color(0xFF344C6E)).tuneForLiquidBackdrop(0.66f, 0.18f)
            val c4 = (richest ?: lightVibrant ?: vibrant ?: dominant ?: Color(0xFF5D92B0)).tuneForLiquidBackdrop(0.72f, 0.22f)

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

private const val HYPER_FLUID_AGSL = """
uniform float2 uResolution;
uniform float uTime;
uniform float uEnergy;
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
    float t = uTime * 0.28;
    float e = clamp(uEnergy, 0.0, 1.2);

    // Two-pass silky domain warp reminiscent of NeriPlayer HyperBackground & Apple Music Mesh
    float2 q = float2(
        sin(uv.y * 3.2 + t * 1.1) + cos(uv.x * 2.3 - t * 0.7),
        cos(uv.x * 3.0 - t * 0.9) + sin(uv.y * 2.5 + t * 0.8)
    ) * (0.11 + e * 0.035);
    float2 p = uv + q;
    p += float2(
        sin(p.y * 4.1 - t * 0.65),
        cos(p.x * 3.7 + t * 0.75)
    ) * (0.055 + e * 0.018);

    float2 c1 = float2(0.24 + 0.24 * sin(t * 0.85), 0.22 + 0.20 * cos(t * 0.72));
    float2 c2 = float2(0.78 + 0.18 * cos(t * 0.78), 0.82 + 0.16 * sin(t * 0.66));
    float2 c3 = float2(0.80 + 0.22 * sin(t * 0.58 + 1.5), 0.26 + 0.22 * cos(t * 0.88));
    float2 c4 = float2(0.22 + 0.22 * cos(t * 0.69 + 2.3), 0.74 + 0.20 * sin(t * 0.80));
    float2 c5 = float2(0.50 + 0.24 * sin(t * 0.52 + 0.8), 0.48 + 0.22 * cos(t * 0.62 + 1.1));

    float w1 = exp(-2.8 * dot(p - c1, p - c1));
    float w2 = exp(-2.5 * dot(p - c2, p - c2));
    float w3 = exp(-3.0 * dot(p - c3, p - c3));
    float w4 = exp(-3.1 * dot(p - c4, p - c4));
    float w5 = exp(-3.6 * dot(p - c5, p - c5)) * (0.72 + e * 0.28);
    float sum = w1 + w2 + w3 + w4 + w5 + 0.001;

    half3 mix5 = mix(uColor1.rgb, uColor4.rgb, half(0.5 + 0.5 * sin(t * 0.6)));
    half3 col = (uColor1.rgb * half(w1) + uColor2.rgb * half(w2) + uColor3.rgb * half(w3) + uColor4.rgb * half(w4) + mix5 * half(w5)) / half(sum);

    // Subtle luminous silk sheen fold breathing with music bass
    float fold = 0.5 + 0.5 * sin((p.x + p.y) * 5.2 - t * 0.9);
    col += uColor4.rgb * half(fold * (0.075 + e * 0.095));

    // Gentle edge vignette for serene white typography legibility
    float vig = smoothstep(1.38, 0.12, length((uv - 0.5) * float2(1.0, 0.88)));
    col *= half(0.62 + 0.38 * vig);

    // Anti-banding dither for OLED
    float grain = (hash21(fragCoord + fract(uTime) * 19.0) - 0.5) * 0.014;
    col = clamp(col + half3(grain), half3(0.04), half3(0.90));
    return half4(col, 1.0);
}
"""

@Composable
fun FluidAuroraBackground(
    atmosphere: ArtworkAtmosphere,
    isPlaying: Boolean,
    motionQuality: MotionQuality,
    modifier: Modifier = Modifier,
    audioEnergy: Float = 0f,
    audioEnergyProvider: (() -> Float)? = null,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val c1State = animateColorAsState(atmosphere.primary, tween(850), label = "auroraC1")
    val c2State = animateColorAsState(atmosphere.secondary, tween(850), label = "auroraC2")
    val c3State = animateColorAsState(atmosphere.tertiary, tween(850), label = "auroraC3")
    val c4State = animateColorAsState(atmosphere.accent, tween(850), label = "auroraC4")

    // Keep animation clock inside State so ONLY Canvas DrawScope invalidates (zero recompositions!)
    // Throttle ambient fluid warp to ~30fps: silky identical visual with 75% less full-screen GPU load.
    val timeState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lifecycleOwner, isPlaying, motionQuality) {
        val speed = when {
            motionQuality == MotionQuality.BALANCED && !isPlaying -> 0.15f
            motionQuality == MotionQuality.BALANCED -> 0.55f
            isPlaying -> 1.15f
            else -> 0.36f
        }
        val minFrameStepNs = if (motionQuality == MotionQuality.RICH) 30_000_000L else 42_000_000L
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = 0L
            var lastEmitNanos = 0L
            while (isActive) {
                val frameTime = withFrameNanos { it }
                if (lastNanos != 0L && (frameTime - lastEmitNanos) >= minFrameStepNs) {
                    val dt = ((frameTime - lastNanos) / 1_000_000_000f).coerceAtMost(0.08f)
                    timeState.floatValue += dt * speed
                    lastNanos = frameTime
                    lastEmitNanos = frameTime
                } else if (lastNanos == 0L) {
                    lastNanos = frameTime
                    lastEmitNanos = frameTime
                }
            }
        }
    }

    val readEnergy = audioEnergyProvider ?: { audioEnergy }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslFluidMeshCanvas(c1State, c2State, c3State, c4State, { timeState.floatValue }, readEnergy, modifier)
    } else {
        FallbackFluidMeshCanvas(c1State, c2State, c3State, c4State, { timeState.floatValue }, modifier)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslFluidMeshCanvas(
    c1State: State<Color>,
    c2State: State<Color>,
    c3State: State<Color>,
    c4State: State<Color>,
    timeProvider: () -> Float,
    energyProvider: () -> Float,
    modifier: Modifier,
) {
    val shader = remember { RuntimeShader(HYPER_FLUID_AGSL) }
    val brush = remember(shader) { ShaderBrush(shader) }
    Canvas(modifier = modifier.fillMaxSize()) {
        val c1 = c1State.value
        val c2 = c2State.value
        val c3 = c3State.value
        val c4 = c4State.value
        shader.setFloatUniform("uResolution", size.width, size.height)
        shader.setFloatUniform("uTime", timeProvider())
        shader.setFloatUniform("uEnergy", energyProvider().coerceIn(0f, 1.2f))
        shader.setFloatUniform("uColor1", c1.red, c1.green, c1.blue, 1f)
        shader.setFloatUniform("uColor2", c2.red, c2.green, c2.blue, 1f)
        shader.setFloatUniform("uColor3", c3.red, c3.green, c3.blue, 1f)
        shader.setFloatUniform("uColor4", c4.red, c4.green, c4.blue, 1f)
        drawRect(brush = brush)
    }
}

@Composable
private fun FallbackFluidMeshCanvas(
    c1State: State<Color>,
    c2State: State<Color>,
    c3State: State<Color>,
    c4State: State<Color>,
    timeProvider: () -> Float,
    modifier: Modifier,
) {
    Box(modifier = modifier.fillMaxSize().background(Color(0xFF0B0E16))) {
        Canvas(Modifier.fillMaxSize()) {
            val c1 = c1State.value
            val c2 = c2State.value
            val c3 = c3State.value
            val c4 = c4State.value
            val t = timeProvider() * 0.25f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = 0.88f), Color.Transparent),
                    center = Offset(size.width * (0.28f + 0.18f * sin(t)), size.height * (0.25f + 0.15f * cos(t))),
                    radius = size.maxDimension * 0.82f,
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c3.copy(alpha = 0.78f), Color.Transparent),
                    center = Offset(size.width * (0.78f + 0.16f * cos(t * 0.8f)), size.height * (0.30f + 0.18f * sin(t))),
                    radius = size.maxDimension * 0.78f,
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c4.copy(alpha = 0.68f), c2.copy(alpha = 0.88f)),
                    center = Offset(size.width * (0.35f + 0.2f * cos(t * 0.7f)), size.height * (0.80f + 0.12f * sin(t))),
                    radius = size.maxDimension * 0.9f,
                )
            )
        }
    }
}
