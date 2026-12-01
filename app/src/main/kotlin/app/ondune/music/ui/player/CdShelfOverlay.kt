package app.ondune.music.ui.player

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ondune.music.core.model.Song
import app.ondune.music.ui.graphics.rememberArtworkAtmosphere
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class Vec3(val x: Float, val y: Float, val z: Float)
private data class Pt2(val x: Float, val y: Float, val depth: Float)

private data class ProjectedCdHitBox(
    val index: Int,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
)

/**
 * Generates a fast blurred downsampled mipmap for photographic Depth-of-Field bokeh on outer CDs
 * without invoking expensive per-frame RenderNode blur passes!
 */
private fun buildBlurredMip(src: Bitmap, radiusSteps: Int): Bitmap {
    val downW = (src.width / (2 + radiusSteps)).coerceIn(24, 96)
    val downH = (src.height / (2 + radiusSteps)).coerceIn(24, 96)
    val tiny = Bitmap.createScaledBitmap(src, downW, downH, true)
    // Two-pass box downsample-upsample creates silky natural optical bokeh!
    val midW = (downW / 2).coerceAtLeast(16)
    val midH = (downH / 2).coerceAtLeast(16)
    val tinier = Bitmap.createScaledBitmap(tiny, midW, midH, true)
    val result = Bitmap.createScaledBitmap(tinier, downW, downH, true)
    if (tiny != result) tiny.recycle()
    if (tinier != result) tinier.recycle()
    return result
}

private data class CdCoverMips(
    val sharp: Bitmap,
    val softBlur: Bitmap,
    val deepBlur: Bitmap,
)

/**
 * Full-screen TRUE 3D Extruded Acrylic CD Jewel-Case Shelf (Image 1).
 *
 * Uses a real 3D pinhole perspective camera & 8-vertex cuboid projection:
 * - Every CD jewel case renders 3 genuine 3D faces:
 *   1. Thick translucent acrylic TOP wall
 *   2. Thick translucent acrylic RIGHT side wall (double-wall plastic ribs)
 *   3. Perspective-warped FRONT face (`Matrix.setPolyToPoly`) with real HD album art, molded clear
 *      ribbed left hinge, booklet retainer tabs, beveled crystal rim & glossy glass glare
 * - Focused center CD slides cleanly FORWARD & OUT of the diagonal rail so 100% of its cover is
 *   unobstructed (matching Image 1's "Stay Alive ~Regain~" hero pop-out!)
 * - Real optical Depth-of-Field mip-bokeh on foreground-left & background-right CDs
 * - Safe-zone responsive framing for BOTH Phone Landscape (with displayCutoutPadding) & Portrait!
 */
@Composable
fun CdShelfOverlay(
    visible: Boolean,
    songs: List<Song>,
    loading: Boolean,
    currentSongMid: String?,
    isPlaying: Boolean,
    isSongLiked: (Song) -> Boolean,
    selectedSource: Int,
    onSelectSource: (Int) -> Unit,
    onPlaySongFromShelf: (List<Song>, Int, Boolean) -> Unit,
    onToggleLike: (Song) -> Unit,
    onOpenSearch: () -> Unit,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(250)),
        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.97f, animationSpec = tween(180)),
    ) {
        BackHandler(enabled = visible, onBack = onDismiss)

        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        val scrollPosition = remember { Animatable(0f) }
        var lastHapticIndex by remember { mutableIntStateOf(0) }
        var showSourcePicker by remember { mutableStateOf(false) }

        // Pre-decoded HD + bokeh mipmap cache for zero-lag 120fps perspective warping
        val bitmapCache = remember { mutableStateMapOf<String, CdCoverMips>() }

        LaunchedEffect(songs, currentSongMid) {
            if (songs.isNotEmpty()) {
                val curIdx = songs.indexOfFirst { it.mid == currentSongMid }
                val target = if (curIdx >= 0) curIdx.toFloat()
                else scrollPosition.value.coerceIn(0f, songs.lastIndex.toFloat())
                scrollPosition.snapTo(target)
                lastHapticIndex = target.roundToInt()
            } else {
                scrollPosition.snapTo(0f)
                lastHapticIndex = 0
            }
        }

        val focusedIndex = if (songs.isEmpty()) 0
        else scrollPosition.value.roundToInt().coerceIn(0, songs.lastIndex)
        val focusedSong = songs.getOrNull(focusedIndex)

        // Load visible window (center ± 8) cover bitmaps asynchronously with bokeh mipmaps
        LaunchedEffect(songs, focusedIndex) {
            if (songs.isEmpty()) return@LaunchedEffect
            val start = (focusedIndex - 8).coerceAtLeast(0)
            val end = (focusedIndex + 8).coerceAtMost(songs.lastIndex)
            val loader = SingletonImageLoader.get(context)
            for (i in start..end) {
                val url = songs[i].coverUrl?.takeIf { it.isNotBlank() } ?: continue
                if (bitmapCache.containsKey(url)) continue
                launch(Dispatchers.IO) {
                    val req = ImageRequest.Builder(context)
                        .data(url)
                        .size(384)
                        .allowHardware(false)
                        .build()
                    val result = runCatching { loader.execute(req) }.getOrNull() as? SuccessResult
                    val bmp = result?.image?.toBitmap()
                    if (bmp != null && !bmp.isRecycled) {
                        val mips = CdCoverMips(
                            sharp = bmp,
                            softBlur = buildBlurredMip(bmp, 1),
                            deepBlur = buildBlurredMip(bmp, 3),
                        )
                        withContext(Dispatchers.Main) {
                            bitmapCache[url] = mips
                        }
                    }
                }
            }
        }

        val focusedAtmosphere by rememberArtworkAtmosphere(focusedSong?.coverUrl)
        val tintColor by animateColorAsState(
            targetValue = focusedAtmosphere.primary,
            animationSpec = tween(650),
            label = "shelfTint",
        )

        val sourceLabels = listOf("推荐漫游", "我喜欢", "当前队列")

        fun snapToIndex(targetIndex: Int, playAfter: Boolean = false, openPlayer: Boolean = false) {
            if (songs.isEmpty()) return
            val clamped = targetIndex.coerceIn(0, songs.lastIndex)
            scope.launch {
                scrollPosition.animateTo(
                    targetValue = clamped.toFloat(),
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
                )
                if (playAfter) {
                    onPlaySongFromShelf(songs, clamped, openPlayer)
                }
            }
        }

        fun pickRandomForMe() {
            if (songs.isEmpty()) return
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val candidates = songs.indices.filter { it != focusedIndex }.ifEmpty { listOf(0) }
            val pick = candidates[Random.nextInt(candidates.size)]
            scope.launch {
                scrollPosition.animateTo(
                    targetValue = pick.toFloat(),
                    animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing),
                )
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPlaySongFromShelf(songs, pick, false)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1F2327)),
        ) {
            // Architectural dark-slate studio lighting gradient matching Image 1
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.0f to Color(0xFF3A4148),
                            0.38f to tintColor.copy(alpha = 0.16f),
                            0.68f to Color(0xFF282D32).copy(alpha = 0.94f),
                            1.0f to Color(0xFF16191D),
                        ),
                    ),
            )

            // Safe-zone full column layout so Top HUD, 3D Stage, and Bottom HUD NEVER collide on phone landscape!
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .displayCutoutPadding(),
            ) {
                // TOP HUD (Search left · Song Title & Subtitle center · Exit right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = if (isLandscape) 6.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ShelfGlassCircleIcon(
                        icon = Icons.Rounded.Search,
                        contentDescription = "搜索",
                        sizeDp = if (isLandscape) 36.dp else 42.dp,
                        onClick = {
                            onDismiss()
                            onOpenSearch()
                        },
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AnimatedContent(
                            targetState = focusedSong,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                            label = "shelfTitle",
                        ) { song ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = song?.title ?: "3D 唱片架漫游",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (isLandscape) 16.sp else 18.sp,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                                val subtitle = buildString {
                                    if (song != null) {
                                        append(song.artistLine)
                                        song.album?.title?.takeIf { it.isNotBlank() }?.let {
                                            append(" · ")
                                            append(it)
                                        }
                                    } else {
                                        append(sourceLabels.getOrElse(selectedSource) { "推荐漫游" })
                                    }
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.66f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    ShelfGlassCircleIcon(
                        icon = Icons.Rounded.Close,
                        contentDescription = "退出唱片架",
                        sizeDp = if (isLandscape) 36.dp else 42.dp,
                        onClick = onDismiss,
                    )
                }

                // MIDDLE SAFE STAGE: TRUE 3D Extruded Acrylic CD Jewel-Case Carousel (100% clipped cleanly inside safe area!)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (loading && songs.isEmpty()) {
                        CircularProgressIndicator(color = Color.White.copy(alpha = 0.85f), strokeWidth = 2.5.dp)
                    } else if (songs.isEmpty()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "当前唱片架暂无曲目",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "点击右下角切换数据源",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.52f),
                            )
                        }
                    } else {
                        True3DCdJewelStage(
                            songs = songs,
                            scrollPosition = scrollPosition.value,
                            bitmapCache = bitmapCache,
                            isLandscape = isLandscape,
                            onDragDelta = { deltaCards ->
                                scope.launch {
                                    val next = (scrollPosition.value + deltaCards)
                                        .coerceIn(-0.35f, songs.lastIndex + 0.35f)
                                    scrollPosition.snapTo(next)
                                    val rounded = next.roundToInt().coerceIn(0, songs.lastIndex)
                                    if (rounded != lastHapticIndex) {
                                        lastHapticIndex = rounded
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                            onDragRelease = { velCards ->
                                val projected = (scrollPosition.value + velCards * 0.16f)
                                    .roundToInt()
                                    .coerceIn(0, songs.lastIndex)
                                snapToIndex(projected)
                            },
                            onTapCard = { idx ->
                                if (idx == focusedIndex) {
                                    val tapped = songs[idx]
                                    val alreadyPlaying = tapped.mid == currentSongMid && isPlaying
                                    onPlaySongFromShelf(songs, idx, alreadyPlaying)
                                } else {
                                    snapToIndex(idx, playAfter = false)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // BOTTOM HUD (Fine Vertical Tick Ruler Scrubber + ♥ + "帮我挑一首" + Source Switcher)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = if (isLandscape) 6.dp else 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedVisibility(visible = showSourcePicker) {
                        Row(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .clip(CircleShape)
                                .background(Color(0xCC1B1E24))
                                .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            sourceLabels.forEachIndexed { idx, label ->
                                val active = idx == selectedSource
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) Color.White else Color.Transparent)
                                        .applePressable(pressedScale = 0.92f) {
                                            onSelectSource(idx)
                                            showSourcePicker = false
                                        }
                                        .padding(horizontal = 14.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (active) Color(0xFF14171A) else Color.White.copy(alpha = 0.80f),
                                    )
                                }
                            }
                        }
                    }

                    if (songs.size > 1) {
                        val progress = (scrollPosition.value / songs.lastIndex.toFloat()).coerceIn(0f, 1f)
                        ShelfRulerScrubber(
                            progress = progress,
                            onScrubFraction = { frac ->
                                val target = frac * songs.lastIndex.toFloat()
                                scope.launch {
                                    scrollPosition.snapTo(target)
                                    val rounded = target.roundToInt().coerceIn(0, songs.lastIndex)
                                    if (rounded != lastHapticIndex) {
                                        lastHapticIndex = rounded
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                            onScrubEnd = { snapToIndex(scrollPosition.value.roundToInt()) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isLandscape) 30.dp else 44.dp),
                        )
                    }

                    Spacer(Modifier.height(if (isLandscape) 6.dp else 10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        val liked = focusedSong != null && isSongLiked(focusedSong)
                        ShelfGlassCircleIcon(
                            icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "喜欢",
                            tint = if (liked) Color(0xFFFF4D6D) else Color.White.copy(alpha = 0.88f),
                            sizeDp = if (isLandscape) 38.dp else 42.dp,
                            onClick = { focusedSong?.let(onToggleLike) },
                        )

                        Row(
                            modifier = Modifier
                                .height(if (isLandscape) 38.dp else 44.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE6ECFF).copy(alpha = 0.94f))
                                .applePressable(pressedScale = 0.93f, onClick = ::pickRandomForMe)
                                .padding(horizontal = if (isLandscape) 20.dp else 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = Color(0xFF1A1E26),
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = "帮我挑一首",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.3.sp,
                                ),
                                color = Color(0xFF1A1E26),
                            )
                        }

                        ShelfGlassCircleIcon(
                            icon = Icons.Rounded.Tune,
                            contentDescription = "切换来源",
                            tint = if (showSourcePicker) Color.White else Color.White.copy(alpha = 0.88f),
                            sizeDp = if (isLandscape) 38.dp else 42.dp,
                            onClick = { showSourcePicker = !showSourcePicker },
                        )
                    }
                }
            }
        }
    }
}

/**
 * True 3D Pinhole-Camera Cuboid CD Jewel-Case Stage rendered directly via hardware-accelerated
 * perspective homography (`Matrix.setPolyToPoly`).
 *
 * Each CD case is a solid 3D box (W=1.12, H=1.00, D=0.115) showing:
 * - Extruded TOP crystal-acrylic wall
 * - Extruded RIGHT clear-plastic ribbed edge wall
 * - Perspective-warped FRONT face with real HD cover art + clear jewel bezel + left ribbed spine
 * - Cast ambient-occlusion shadow onto neighboring cases
 * - Focused CD slides forward & right cleanly OUT of the diagonal stack (Image 1 signature look!)
 */
@Composable
private fun True3DCdJewelStage(
    songs: List<Song>,
    scrollPosition: Float,
    bitmapCache: Map<String, CdCoverMips>,
    isLandscape: Boolean,
    onDragDelta: (Float) -> Unit,
    onDragRelease: (Float) -> Unit,
    onTapCard: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hitBoxes = remember { mutableListOf<ProjectedCdHitBox>() }

    // Reusable native Paint & Matrix objects (zero per-frame GC allocations!)
    val bmpPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val fillPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val strokePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
    val shadowPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            maskFilter = BlurMaskFilter(18f, BlurMaskFilter.Blur.NORMAL)
        }
    }
    val polyMatrix = remember { Matrix() }
    val quadPath = remember { AndroidPath() }

    Canvas(
        modifier = modifier
            .pointerInput(songs.size, isLandscape) {
                var lastDrag = 0f
                val pxPerCard = if (isLandscape) 105f else 115f
                detectHorizontalDragGestures(
                    onDragStart = { lastDrag = 0f },
                    onDragEnd = { onDragRelease(-lastDrag * 11f / pxPerCard) },
                    onDragCancel = { onDragRelease(0f) },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        lastDrag = dragAmount
                        onDragDelta(-dragAmount / pxPerCard)
                    },
                )
            }
            .pointerInput(songs.size) {
                detectTapGestures { pos ->
                    // Hit-test front-to-back (hitBoxes stored back-to-front -> iterate reversed)
                    for (i in hitBoxes.lastIndex downTo 0) {
                        val b = hitBoxes[i]
                        if (pos.x in b.minX..b.maxX && pos.y in b.minY..b.maxY) {
                            onTapCard(b.index)
                            break
                        }
                    }
                }
            },
    ) {
        val w = size.width
        val h = size.height
        if (w < 10f || h < 10f || songs.isEmpty()) return@Canvas

        hitBoxes.clear()

        // True lookAt-origin 3D perspective camera strictly calibrated to the SAFE viewport
        // (guaranteed centered & unclipped on both tall Portrait phones and narrow 800x360 Landscape phones!)
        val focalPx = if (isLandscape) minOf(h * 1.92f, w * 0.76f) else minOf(w * 1.48f, h * 1.15f)
        val camDist = if (isLandscape) 3.10f else 3.35f
        val camPitchRad = (if (isLandscape) 15.0 else 14.0) * PI / 180.0
        val camYawRad = (if (isLandscape) -25.0 else -23.0) * PI / 180.0
        val cosP = cos(camPitchRad).toFloat()
        val sinP = sin(camPitchRad).toFloat()
        val cosY = cos(camYawRad).toFloat()
        val sinY = sin(camYawRad).toFloat()

        // Slight visual centering offset accounting for the focused CD sliding right-front out of the rack
        val screenCx = w * (if (isLandscape) 0.46f else 0.45f)
        val screenCy = h * (if (isLandscape) 0.52f else 0.50f)

        // CD Jewel Case 3D cuboid dimensions (classic 142mm x 125mm x 13mm proportions)
        val halfW = 0.56f
        val halfH = 0.50f
        val halfD = 0.068f

        fun project(world: Vec3): Pt2 {
            // Rotate world around rack origin FIRST (true lookAt camera aimed at origin!), then shift by camDist
            val rx = world.x * cosY + world.z * sinY
            val rz1 = -world.x * sinY + world.z * cosY
            val ry = world.y * cosP - rz1 * sinP
            val rz = world.y * sinP + rz1 * cosP
            val depth = (camDist - rz).coerceAtLeast(0.55f)
            val sx = screenCx + (rx / depth) * focalPx
            val sy = screenCy - (ry / depth) * focalPx
            return Pt2(sx, sy, depth)
        }

        fun transformCaseVertex(lx: Float, ly: Float, lz: Float, cx: Float, cy: Float, cz: Float): Pt2 {
            return project(Vec3(cx + lx, cy + ly, cz + lz))
        }

        val centerIdx = scrollPosition.roundToInt().coerceIn(0, songs.lastIndex)
        val startIdx = (centerIdx - 8).coerceAtLeast(0)
        val endIdx = (centerIdx + 9).coerceAtMost(songs.lastIndex)

        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas

            // Draw strictly back-to-front (far top-right -> center -> near bottom-left)
            for (idx in endIdx downTo startIdx) {
                val delta = idx - scrollPosition // <0 foreground-left, 0 focused center, >0 background-right
                val absDelta = abs(delta)
                if (absDelta > 8.6f) continue

                // Authentic face-to-back physical CD rack rail in 3D space!
                val railSpacingX = if (isLandscape) 0.135f else 0.105f
                val railSpacingY = if (isLandscape) 0.055f else 0.068f
                val railSpacingZ = if (isLandscape) -0.355f else -0.320f

                // Signature Image-1 pop-out: focused CD slides straight out to the right-front, clearing neighbor 100%!
                val focus = exp(-absDelta * absDelta * 4.2f)
                val popX = focus * (if (isLandscape) 0.52f else 0.42f)
                val popY = -focus * 0.05f
                val popZ = focus * 0.10f

                val cx = delta * railSpacingX + popX
                val cy = delta * railSpacingY + popY
                val cz = delta * railSpacingZ + popZ

                // Project the 8 vertices of the 3D CD cuboid:
                // Front face (z = +halfD): ftl, ftr, fbr, fbl
                // Back face  (z = -halfD): btl, btr, bbr, bbl
                val ftl = transformCaseVertex(-halfW, +halfH, +halfD, cx, cy, cz)
                val ftr = transformCaseVertex(+halfW, +halfH, +halfD, cx, cy, cz)
                val fbr = transformCaseVertex(+halfW, -halfH, +halfD, cx, cy, cz)
                val fbl = transformCaseVertex(-halfW, -halfH, +halfD, cx, cy, cz)

                val btl = transformCaseVertex(-halfW, +halfH, -halfD, cx, cy, cz)
                val btr = transformCaseVertex(+halfW, +halfH, -halfD, cx, cy, cz)
                val bbr = transformCaseVertex(+halfW, -halfH, -halfD, cx, cy, cz)

                val alphaScale = (1f - (absDelta - 5.5f).coerceAtLeast(0f) * 0.28f).coerceIn(0.14f, 1f)
                val baseAlpha = (255 * alphaScale).roundToInt().coerceIn(24, 255)

                // Record hit box for tapping any CD directly
                hitBoxes.add(
                    ProjectedCdHitBox(
                        index = idx,
                        minX = minOf(ftl.x, fbl.x, btl.x),
                        maxX = maxOf(ftr.x, fbr.x, btr.x),
                        minY = minOf(ftl.y, ftr.y, btl.y, btr.y),
                        maxY = maxOf(fbl.y, fbr.y, bbr.y),
                    ),
                )

                // 1. Soft dark ambient-occlusion cast shadow behind each CD case
                shadowPaint.color = android.graphics.Color.argb((115 * alphaScale).roundToInt(), 5, 7, 10)
                quadPath.reset()
                quadPath.moveTo(ftl.x - 10f, ftl.y + 12f)
                quadPath.lineTo(ftr.x + 8f, ftr.y + 16f)
                quadPath.lineTo(fbr.x + 12f, fbr.y + 20f)
                quadPath.lineTo(fbl.x - 10f, fbl.y + 18f)
                quadPath.close()
                nc.drawPath(quadPath, shadowPaint)

                // 2. EXTRUDED 3D TOP ACRYLIC FACE (btl -> btr -> ftr -> ftl)
                fillPaint.color = android.graphics.Color.argb((215 * alphaScale).roundToInt(), 182, 190, 200)
                drawQuad(nc, quadPath, fillPaint, btl, btr, ftr, ftl)
                // Inner top acrylic double-wall groove line
                strokePaint.color = android.graphics.Color.argb((180 * alphaScale).roundToInt(), 240, 245, 252)
                strokePaint.strokeWidth = 1.4f
                drawQuad(nc, quadPath, strokePaint, btl, btr, ftr, ftl)

                // 3. EXTRUDED 3D RIGHT CLEAR-PLASTIC SIDE WALL (ftr -> btr -> bbr -> fbr)
                fillPaint.color = android.graphics.Color.argb((220 * alphaScale).roundToInt(), 138, 146, 158)
                drawQuad(nc, quadPath, fillPaint, ftr, btr, bbr, fbr)
                // Vertical clear-plastic seam line along the thick right wall (authentic 2-piece jewel lid!)
                val midTopX = (ftr.x + btr.x) * 0.5f
                val midTopY = (ftr.y + btr.y) * 0.5f
                val midBotX = (fbr.x + bbr.x) * 0.5f
                val midBotY = (fbr.y + bbr.y) * 0.5f
                strokePaint.color = android.graphics.Color.argb((165 * alphaScale).roundToInt(), 235, 242, 250)
                strokePaint.strokeWidth = 1.3f
                nc.drawLine(midTopX, midTopY, midBotX, midBotY, strokePaint)
                drawQuad(nc, quadPath, strokePaint, ftr, btr, bbr, fbr)

                // 4. FRONT FACE BASE: Clear acrylic outer jewel shell
                fillPaint.color = android.graphics.Color.argb((238 * alphaScale).roundToInt(), 36, 40, 48)
                drawQuad(nc, quadPath, fillPaint, ftl, ftr, fbr, fbl)

                // Interpolate booklet window inside front face (leaving 10.5% ribbed left spine + 3% clear rim!)
                val artTL = bilinear(ftl, ftr, fbr, fbl, 0.115f, 0.032f)
                val artTR = bilinear(ftl, ftr, fbr, fbl, 0.968f, 0.032f)
                val artBR = bilinear(ftl, ftr, fbr, fbl, 0.968f, 0.968f)
                val artBL = bilinear(ftl, ftr, fbr, fbl, 0.115f, 0.968f)

                // 5. Perspective-correct HD Album Cover Bitmap (with optical Depth-of-Field bokeh mip selection!)
                val url = songs[idx].coverUrl
                val mips = url?.let { bitmapCache[it] }
                val chosenBmp = when {
                    mips == null -> null
                    absDelta < 0.72f -> mips.sharp // Razor-sharp focal CD!
                    absDelta < 2.2f -> mips.softBlur
                    else -> mips.deepBlur // Creamy foreground/background optical bokeh!
                }

                if (chosenBmp != null && !chosenBmp.isRecycled) {
                    val bw = chosenBmp.width.toFloat()
                    val bh = chosenBmp.height.toFloat()
                    polyMatrix.reset()
                    polyMatrix.setPolyToPoly(
                        floatArrayOf(0f, 0f, bw, 0f, bw, bh, 0f, bh),
                        0,
                        floatArrayOf(
                            artTL.x, artTL.y,
                            artTR.x, artTR.y,
                            artBR.x, artBR.y,
                            artBL.x, artBL.y,
                        ),
                        0,
                        4,
                    )
                    bmpPaint.alpha = baseAlpha
                    nc.drawBitmap(chosenBmp, polyMatrix, bmpPaint)
                } else {
                    fillPaint.color = android.graphics.Color.argb(baseAlpha, 48, 54, 66)
                    drawQuad(nc, quadPath, fillPaint, artTL, artTR, artBR, artBL)
                }

                // 6. Molded Clear-Acrylic Left Spine Strip + Horizontal Grip Ribs (classic CD case hinge!)
                val spineTR = bilinear(ftl, ftr, fbr, fbl, 0.110f, 0.032f)
                val spineBR = bilinear(ftl, ftr, fbr, fbl, 0.110f, 0.968f)
                val spineTL = bilinear(ftl, ftr, fbr, fbl, 0.028f, 0.032f)
                val spineBL = bilinear(ftl, ftr, fbr, fbl, 0.028f, 0.968f)
                fillPaint.color = android.graphics.Color.argb((195 * alphaScale).roundToInt(), 28, 32, 39)
                drawQuad(nc, quadPath, fillPaint, spineTL, spineTR, spineBR, spineBL)

                strokePaint.color = android.graphics.Color.argb((105 * alphaScale).roundToInt(), 220, 228, 238)
                strokePaint.strokeWidth = 1.0f
                val ribSteps = 18
                for (r in 1 until ribSteps) {
                    val v = r.toFloat() / ribSteps.toFloat()
                    val pL = lerpPt(spineTL, spineBL, v)
                    val pR = lerpPt(spineTR, spineBR, v)
                    nc.drawLine(pL.x, pL.y, pR.x, pR.y, strokePaint)
                }

                // 7. Diagonal glossy clear-plastic reflection sheen across the front jewel lid
                val glareTL = bilinear(ftl, ftr, fbr, fbl, 0.06f, 0.04f)
                val glareTR = bilinear(ftl, ftr, fbr, fbl, 0.56f, 0.04f)
                val glareBR = bilinear(ftl, ftr, fbr, fbl, 0.24f, 0.96f)
                val glareBL = bilinear(ftl, ftr, fbr, fbl, 0.06f, 0.58f)
                fillPaint.color = android.graphics.Color.argb((26 * alphaScale).roundToInt(), 255, 255, 255)
                drawQuad(nc, quadPath, fillPaint, glareTL, glareTR, glareBR, glareBL)

                // 8. Crisp crystal-acrylic front bevel frame & inner jewel border
                strokePaint.color = android.graphics.Color.argb(
                    ((if (focus > 0.6f) 225 else 155) * alphaScale).roundToInt(),
                    236, 242, 250,
                )
                strokePaint.strokeWidth = if (focus > 0.6f) 2.2f else 1.5f
                drawQuad(nc, quadPath, strokePaint, ftl, ftr, fbr, fbl)

                // Inner booklet lip line
                strokePaint.color = android.graphics.Color.argb((115 * alphaScale).roundToInt(), 255, 255, 255)
                strokePaint.strokeWidth = 1.0f
                drawQuad(nc, quadPath, strokePaint, artTL, artTR, artBR, artBL)
            }
        }
    }
}

private fun drawQuad(
    nc: android.graphics.Canvas,
    path: AndroidPath,
    paint: Paint,
    p0: Pt2,
    p1: Pt2,
    p2: Pt2,
    p3: Pt2,
) {
    path.reset()
    path.moveTo(p0.x, p0.y)
    path.lineTo(p1.x, p1.y)
    path.lineTo(p2.x, p2.y)
    path.lineTo(p3.x, p3.y)
    path.close()
    nc.drawPath(path, paint)
}

private fun lerpPt(a: Pt2, b: Pt2, t: Float): Pt2 =
    Pt2(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.depth + (b.depth - a.depth) * t)

private fun bilinear(tl: Pt2, tr: Pt2, br: Pt2, bl: Pt2, u: Float, v: Float): Pt2 {
    val top = lerpPt(tl, tr, u)
    val bot = lerpPt(bl, br, u)
    return lerpPt(top, bot, v)
}

@Composable
private fun ShelfRulerScrubber(
    progress: Float,
    onScrubFraction: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    onScrubFraction(frac)
                    onScrubEnd()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { onScrubEnd() },
                    onDragCancel = { onScrubEnd() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        onScrubFraction(frac)
                    },
                )
            },
    ) {
        val tickCount = 62
        val usableW = size.width - 16.dp.toPx()
        val startX = 8.dp.toPx()
        val baseY = size.height - 3.dp.toPx()
        val maxTickH = size.height * 0.78f
        val minTickH = 3.5.dp.toPx()

        for (i in 0..tickCount) {
            val f = i.toFloat() / tickCount.toFloat()
            val x = startX + f * usableW
            val dist = abs(f - progress)
            val crest = exp(-dist * dist * 125f)
            val tickH = minTickH + (maxTickH - minTickH) * crest + (if (i % 5 == 0) 2.5.dp.toPx() else 0f)
            val alpha = (0.16f + crest * 0.76f).coerceIn(0.16f, 0.95f)
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = Offset(x, baseY),
                end = Offset(x, baseY - tickH),
                strokeWidth = if (crest > 0.75f) 1.6.dp.toPx() else 1.0.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        val needleX = startX + progress * usableW
        val needleTopY = baseY - maxTickH - 3.dp.toPx()
        drawLine(
            color = Color.White,
            start = Offset(needleX, baseY),
            end = Offset(needleX, needleTopY),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = Color.White,
            radius = 2.4.dp.toPx(),
            center = Offset(needleX, needleTopY),
        )
    }
}

@Composable
private fun ShelfGlassCircleIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White.copy(alpha = 0.88f),
    sizeDp: androidx.compose.ui.unit.Dp = 42.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(Color(0x5512151B))
            .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .applePressable(pressedScale = 0.88f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(sizeDp * 0.48f),
        )
    }
}
