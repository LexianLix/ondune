package app.ondune.music.ui.player

import android.content.res.Configuration
import android.graphics.Bitmap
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
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.Album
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
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.ondune.music.core.model.Song
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import app.ondune.music.ui.graphics.OdometerText
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.VoiceMatrixIndicator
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
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 1:1 Pixel-Faithful Image-1 3D Transparent Acrylic CD Jewel-Case Shelf.
 *
 * Exact architectural & optical fidelity:
 * - Full-bleed edge-to-edge diagonal CD ribbon sweeping from bottom-left corner to top-right corner
 * - Isometric-perspective 3D CD Jewel Cases (vertical left/right edges, down-right top/bottom slant,
 *   thick extruded transparent-acrylic TOP wall + thick extruded RIGHT double-wall plastic edge,
 *   molded ribbed left spine, perspective-mapped HD album booklet via Matrix.setPolyToPoly, glass glare)
 * - Selected center CD smoothly pulls OUT down-right along its rail plane (100% unobstructed!)
 * - Whole-object GPU RenderEffect Depth-of-Field blur (`Modifier.blur`) melting BOTH the cover AND
 *   the plastic acrylic frame of outer CDs into silky camera bokeh
 * - Floating transparent Image-1 HUD: Search · Title/Subtitle · Exit + Full-width Wave Ruler +
 *   ♥ | 🔀 帮我挑一首 | 🎚️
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
        var coverFlowMode by remember { mutableStateOf(false) }

        val bitmapCache = remember { mutableStateMapOf<String, Bitmap>() }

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

        // Preload visible center ± 9 HD cover bitmaps smoothly off the UI thread
        LaunchedEffect(songs, focusedIndex) {
            if (songs.isEmpty()) return@LaunchedEffect
            val start = (focusedIndex - 9).coerceAtLeast(0)
            val end = (focusedIndex + 9).coerceAtMost(songs.lastIndex)
            val loader = SingletonImageLoader.get(context)
            for (i in start..end) {
                val url = songs[i].coverUrl?.takeIf { it.isNotBlank() } ?: continue
                if (bitmapCache.containsKey(url)) continue
                launch(Dispatchers.IO) {
                    val req = ImageRequest.Builder(context)
                        .data(url)
                        .size(420)
                        .allowHardware(false)
                        .build()
                    val result = runCatching { loader.execute(req) }.getOrNull() as? SuccessResult
                    val bmp = result?.image?.toBitmap()
                    if (bmp != null && !bmp.isRecycled) {
                        withContext(Dispatchers.Main) {
                            bitmapCache[url] = bmp
                        }
                    }
                }
            }
        }

        val focusedAtmosphere by rememberArtworkAtmosphere(focusedSong?.coverUrl)
        val subtleTint by animateColorAsState(
            targetValue = focusedAtmosphere.primary,
            animationSpec = tween(700),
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
                if (playAfter) onPlaySongFromShelf(songs, clamped, openPlayer)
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

        Box(modifier = Modifier.fillMaxSize()) {
            // 1. Exact Image-1 cool slate architectural diagonal studio gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            0.0f to Color(0xFF4C5559),
                            0.45f to Color(0xFF394145),
                            1.0f to Color(0xFF21282C),
                        ),
                    ),
            )
            // Very soft ambient whisper from active CD cover
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.0f to subtleTint.copy(alpha = 0.12f),
                            0.70f to Color.Transparent,
                        ),
                    ),
            )

            // 2. FULL-SCREEN 3D STAGE: DIAGONAL ACRYLIC CD RIBBON <-> 3D PERSPECTIVE COVER FLOW
            if (loading && songs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    VoiceMatrixIndicator(color = Color.White.copy(alpha = 0.9f), size = 34.dp)
                }
            } else if (songs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("当前唱片架暂无曲目", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.86f))
                        Spacer(Modifier.height(8.dp))
                        Text("点击右下角切换数据源", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.56f))
                    }
                }
            } else if (coverFlowMode) {
                CoverFlow3dShelfStage(
                    songs = songs,
                    scrollPosition = scrollPosition.value,
                    onDragDelta = { deltaCards ->
                        scope.launch {
                            val next = (scrollPosition.value + deltaCards).coerceIn(-0.35f, songs.lastIndex + 0.35f)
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
            } else {
                ExactImage1CdRibbon(
                    songs = songs,
                    scrollPosition = scrollPosition.value,
                    bitmapCache = bitmapCache,
                    isLandscape = isLandscape,
                    onDragDelta = { deltaCards ->
                        scope.launch {
                            val next = (scrollPosition.value + deltaCards).coerceIn(-0.35f, songs.lastIndex + 0.35f)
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

            // 3. FLOATING TRANSPARENT TOP HUD (EXACT IMAGE 1 POSITIONING!)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 20.dp, vertical = if (isLandscape) 10.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ShelfCircleButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = "搜索",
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
                    // Dual 3D Shelf View Pill + Odometer index readout
                    if (songs.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(0.7.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                                    .applePressable(pressedScale = 0.92f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        coverFlowMode = !coverFlowMode
                                    }
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = if (coverFlowMode) "Cover Flow 3D ⇄" else "斜列唱片架 ⇄",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp),
                                    color = Color.White.copy(alpha = 0.94f),
                                )
                            }
                            OdometerText(
                                text = "${(focusedIndex + 1).toString().padStart(2, '0')} / ${songs.size.toString().padStart(2, '0')}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp),
                                color = Color.White.copy(alpha = 0.68f),
                            )
                        }
                    }
                    AnimatedContent(
                        targetState = focusedSong,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "shelfTitleExact",
                    ) { song ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = song?.title ?: "唱片架漫游",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isLandscape) 17.sp else 18.sp,
                                    shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), offset = Offset(0f, 2f), blurRadius = 8f),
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
                                style = MaterialTheme.typography.labelSmall.copy(
                                    shadow = Shadow(color = Color.Black.copy(alpha = 0.50f), offset = Offset(0f, 1.5f), blurRadius = 6f),
                                ),
                                color = Color.White.copy(alpha = 0.74f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                ShelfCircleButton(
                    icon = Icons.Rounded.Album,
                    contentDescription = "返回列表视图",
                    onClick = onDismiss,
                )
            }

            // 4. FLOATING TRANSPARENT BOTTOM HUD (EXACT IMAGE 1 ACOUSTIC RULER + ♥ + 帮我挑一首 + 🎚️)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 22.dp, vertical = if (isLandscape) 10.dp else 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedVisibility(
                    visible = showSourcePicker,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.90f),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f),
                ) {
                    Row(
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC1E2428))
                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        sourceLabels.forEachIndexed { idx, label ->
                            val active = idx == selectedSource
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) Color(0xFFE4EAFA) else Color.Transparent)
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
                                    color = if (active) Color(0xFF1A2026) else Color.White.copy(alpha = 0.84f),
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
                            .height(if (isLandscape) 44.dp else 52.dp),
                    )
                }

                Spacer(Modifier.height(if (isLandscape) 6.dp else 10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    val liked = focusedSong != null && isSongLiked(focusedSong)
                    val heartScale by animateFloatAsState(
                        targetValue = if (liked) 1.15f else 1.0f,
                        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
                        label = "shelfHeart",
                    )
                    ShelfCircleButton(
                        icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "喜欢",
                        tint = if (liked) Color(0xFFFF4D6D) else Color(0xFFE07A8D),
                        iconScale = heartScale,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            focusedSong?.let(onToggleLike)
                        },
                    )

                    Row(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE4E9FA))
                            .applePressable(pressedScale = 0.92f, onClick = ::pickRandomForMe)
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = Color(0xFF1F242C),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "帮我挑一首",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp,
                            ),
                            color = Color(0xFF1F242C),
                        )
                    }

                    ShelfCircleButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "切换数据源",
                        tint = if (showSourcePicker) Color.White else Color.White.copy(alpha = 0.82f),
                        onClick = { showSourcePicker = !showSourcePicker },
                    )
                }
            }
        }
    }
}

/**
 * Full-bleed diagonal ribbon of isometric-perspective 3D CD Jewel Cases with whole-case GPU bokeh.
 * Every measured ratio matches Image 1 (`Stay Alive ~Regain~`):
 * - Slanted down-right front face (`slope = +0.425 * faceW`), strictly vertical left & right edges
 * - Visible extruded clear-acrylic TOP wall & RIGHT double-wall plastic edge
 * - Selected center CD (`delta ≈ 0`) pulls cleanly OUT down-right (`+0.58 * faceW, +0.25 * faceW`)
 * - Entire outer CD cases (cover + acrylic shell + rim!) blur smoothly via native GPU RenderEffect!
 */
@Composable
private fun ExactImage1CdRibbon(
    songs: List<Song>,
    scrollPosition: Float,
    bitmapCache: Map<String, Bitmap>,
    isLandscape: Boolean,
    onDragDelta: (Float) -> Unit,
    onDragRelease: (Float) -> Unit,
    onTapCard: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier.pointerInput(songs.size, isLandscape) {
            var lastDrag = 0f
            val pxPerCard = if (isLandscape) 95f else 108f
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
        },
        contentAlignment = Alignment.Center,
    ) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }

        // Exact Image-1 front face size: ~23.5% of screen width in landscape (matches Stay Alive 0.495..0.720W!),
        // ~48% of screen width in portrait so it stays bold & commanding one-handed!
        val faceW: Dp = if (isLandscape) {
            minOf(maxWidth * 0.24f, maxHeight * 0.46f).coerceIn(135.dp, 240.dp)
        } else {
            minOf(maxWidth * 0.48f, maxHeight * 0.28f).coerceIn(165.dp, 235.dp)
        }
        val faceH: Dp = faceW * 1.03f
        val faceWPx = with(density) { faceW.toPx() }
        val faceHPx = with(density) { faceH.toPx() }

        // Exact Image-1 diagonal rail spacing (bottom-left -> top-right domino cascade!)
        val stepXPx = faceWPx * (if (isLandscape) 0.195f else 0.175f)
        val stepYPx = -faceHPx * (if (isLandscape) 0.165f else 0.185f)

        // Anchor rack center slightly upper-left of dead center so the pulled-out focused CD sits right in optical center!
        val rackBaseX = -faceWPx * (if (isLandscape) 0.34f else 0.24f)
        val rackBaseY = -faceHPx * (if (isLandscape) 0.18f else 0.12f)

        val centerIdx = scrollPosition.roundToInt().coerceIn(0, songs.lastIndex)
        val startIdx = (centerIdx - 8).coerceAtLeast(0)
        val endIdx = (centerIdx + 9).coerceAtMost(songs.lastIndex)

        for (idx in endIdx downTo startIdx) {
            val delta = idx - scrollPosition
            val absDelta = abs(delta)
            if (absDelta > 8.5f) continue

            // Smooth pull-out along the CD's own down-right face plane (100% clears delta=-1 & delta=+1!)
            val focus = exp(-absDelta * absDelta * 4.5f)
            val popXPx = focus * faceWPx * (if (isLandscape) 0.62f else 0.48f)
            val popYPx = focus * faceWPx * (if (isLandscape) 0.265f else 0.205f)

            // Subtle quadratic foreshortening along the diagonal ribbon (near bottom-left slightly larger, far top-right smaller)
            val scale = (1.0f - delta * 0.028f + focus * 0.04f).coerceIn(0.64f, 1.32f)
            val tx = rackBaseX + delta * stepXPx + popXPx
            val ty = rackBaseY + delta * stepYPx + popYPx

            // Whole-case GPU optical Depth-of-Field blur: focused CD & immediate neighbors razor-sharp,
            // foreground-left (delta < -2) & far-right (delta > +3.5) dissolve into true camera bokeh!
            val dofBlurDp = when {
                focus > 0.45f -> 0.dp
                delta < -1.8f -> ((-delta - 1.8f) * 2.3f).coerceIn(0f, 13f).dp
                delta > 3.2f -> ((delta - 3.2f) * 1.9f).coerceIn(0f, 11f).dp
                else -> 0.dp
            }

            // Z-order: nearer (lower delta) overlaps farther (higher delta), while pulled-out focused CD elevates cleanly in front!
            val zOrder = -delta + focus * 3.8f
            val alpha = (1f - (absDelta - 6.2f).coerceAtLeast(0f) * 0.34f).coerceIn(0.16f, 1f)

            val song = songs[idx]
            val bmp = song.coverUrl?.let { bitmapCache[it] }

            Isometric3DCdJewelCase(
                bitmap = bmp,
                faceW = faceW,
                faceH = faceH,
                isFocused = focus > 0.65f,
                onClick = { onTapCard(idx) },
                modifier = Modifier
                    .zIndex(zOrder)
                    .graphicsLayer {
                        translationX = tx
                        translationY = ty
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                    .then(
                        if (dofBlurDp > 0.3.dp) {
                            Modifier.blur(dofBlurDp, BlurredEdgeTreatment.Unbounded)
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}

/**
 * Single physical 3D Transparent Acrylic CD Jewel Case matching Image 1 pixel-for-pixel:
 * - Vertical left & right edges, top & bottom edges sloping down-right (+0.425 * faceW)
 * - Extruded 3D clear-acrylic TOP wall + extruded 3D RIGHT double-wall plastic edge
 * - Molded left ribbed spine, perspective-mapped HD album art, diagonal plastic glare, drop shadow
 */
@Composable
private fun Isometric3DCdJewelCase(
    bitmap: Bitmap?,
    faceW: Dp,
    faceH: Dp,
    isFocused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Extra box headroom for top & right extruded 3D acrylic thickness + bottom slope
    val slopeH = faceW * 0.425f
    val thickX = faceW * 0.058f
    val thickY = faceW * 0.044f
    val totalW = faceW + thickX + 6.dp
    val totalH = faceH + slopeH + thickY + 8.dp

    val bmpPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val fillPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val strokePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
    val polyMatrix = remember { Matrix() }
    val path = remember { AndroidPath() }

    Canvas(
        modifier = modifier
            .size(width = totalW, height = totalH)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        val fw = faceW.toPx()
        val fh = faceH.toPx()
        val sy = slopeH.toPx()
        val tx = thickX.toPx()
        val ty = thickY.toPx()

        // Front face 4 corners (exact Image-1 isometric-perspective parallelogram!)
        val x0 = 2.dp.toPx()
        val y0 = ty + 2.dp.toPx()
        val ftlX = x0
        val ftlY = y0
        val ftrX = x0 + fw
        val ftrY = y0 + sy
        val fbrX = x0 + fw
        val fbrY = y0 + sy + fh
        val fblX = x0
        val fblY = y0 + fh

        // Back extruded 3D wall corners (shifted up-right by +tx, -ty!)
        val btlX = ftlX + tx
        val btlY = ftlY - ty
        val btrX = ftrX + tx
        val btrY = ftrY - ty
        val bbrX = fbrX + tx
        val bbrY = fbrY - ty

        fun quad(nc: android.graphics.Canvas, p: Paint, ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float) {
            path.reset()
            path.moveTo(ax, ay)
            path.lineTo(bx, by)
            path.lineTo(cx, cy)
            path.lineTo(dx, dy)
            path.close()
            nc.drawPath(path, p)
        }

        fun lerp2(ax: Float, ay: Float, bx: Float, by: Float, t: Float): Pair<Float, Float> =
            (ax + (bx - ax) * t) to (ay + (by - ay) * t)

        fun facePt(u: Float, v: Float): Pair<Float, Float> {
            val top = lerp2(ftlX, ftlY, ftrX, ftrY, u)
            val bot = lerp2(fblX, fblY, fbrX, fbrY, u)
            return lerp2(top.first, top.second, bot.first, bot.second, v)
        }

        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas

            // 1. Subtle physical drop shadow beneath the bottom & left of the case
            fillPaint.color = android.graphics.Color.argb(if (isFocused) 92 else 74, 6, 9, 12)
            quad(
                nc, fillPaint,
                ftlX - 4f, ftlY + 8f,
                ftrX + tx * 0.4f, ftrY + 12f,
                fbrX + tx * 0.4f, fbrY + 14f,
                fblX - 4f, fblY + 12f,
            )

            // 2. EXTRUDED 3D TOP TRANSPARENT ACRYLIC WALL
            fillPaint.color = android.graphics.Color.argb(232, 186, 193, 200)
            quad(nc, fillPaint, btlX, btlY, btrX, btrY, ftrX, ftrY, ftlX, ftlY)
            // Inner translucent tray step line along top acrylic thickness
            val tMidL = lerp2(btlX, btlY, ftlX, ftlY, 0.52f)
            val tMidR = lerp2(btrX, btrY, ftrX, ftrY, 0.52f)
            strokePaint.color = android.graphics.Color.argb(150, 96, 104, 114)
            strokePaint.strokeWidth = 1.2f
            nc.drawLine(tMidL.first, tMidL.second, tMidR.first, tMidR.second, strokePaint)
            strokePaint.color = android.graphics.Color.argb(220, 240, 245, 250)
            strokePaint.strokeWidth = 1.25f
            quad(nc, strokePaint, btlX, btlY, btrX, btrY, ftrX, ftrY, ftlX, ftlY)

            // 3. EXTRUDED 3D RIGHT TRANSPARENT ACRYLIC DOUBLE-WALL EDGE
            fillPaint.color = android.graphics.Color.argb(236, 152, 160, 168)
            quad(nc, fillPaint, ftrX, ftrY, btrX, btrY, bbrX, bbrY, fbrX, fbrY)
            // Classic two-piece vertical seam + inner ridge on right side of jewel case
            val rMidT = lerp2(ftrX, ftrY, btrX, btrY, 0.48f)
            val rMidB = lerp2(fbrX, fbrY, bbrX, bbrY, 0.48f)
            strokePaint.color = android.graphics.Color.argb(165, 72, 79, 88)
            strokePaint.strokeWidth = 1.3f
            nc.drawLine(rMidT.first, rMidT.second, rMidB.first, rMidB.second, strokePaint)
            strokePaint.color = android.graphics.Color.argb(215, 232, 238, 246)
            strokePaint.strokeWidth = 1.2f
            quad(nc, strokePaint, ftrX, ftrY, btrX, btrY, bbrX, bbrY, fbrX, fbrY)

            // 4. FRONT FACE: Clear outer acrylic tray base
            fillPaint.color = android.graphics.Color.argb(248, 174, 181, 189)
            quad(nc, fillPaint, ftlX, ftlY, ftrX, ftrY, fbrX, fbrY, fblX, fblY)

            // Inner dark tray backing inside outer clear bevel
            val inTL = facePt(0.025f, 0.024f)
            val inTR = facePt(0.975f, 0.024f)
            val inBR = facePt(0.975f, 0.976f)
            val inBL = facePt(0.025f, 0.976f)
            fillPaint.color = android.graphics.Color.argb(255, 28, 32, 38)
            quad(nc, fillPaint, inTL.first, inTL.second, inTR.first, inTR.second, inBR.first, inBR.second, inBL.first, inBL.second)

            // 5. LEFT RIBBED CLEAR-ACRYLIC SPINE (classic CD jewel case hinge!)
            val spTL = facePt(0.026f, 0.026f)
            val spTR = facePt(0.105f, 0.026f)
            val spBR = facePt(0.105f, 0.974f)
            val spBL = facePt(0.026f, 0.974f)
            fillPaint.color = android.graphics.Color.argb(235, 36, 41, 48)
            quad(nc, fillPaint, spTL.first, spTL.second, spTR.first, spTR.second, spBR.first, spBR.second, spBL.first, spBL.second)
            strokePaint.color = android.graphics.Color.argb(95, 218, 226, 236)
            strokePaint.strokeWidth = 0.95f
            for (r in 1..20) {
                val v = r / 21f
                val l = lerp2(spTL.first, spTL.second, spBL.first, spBL.second, v)
                val rr = lerp2(spTR.first, spTR.second, spBR.first, spBR.second, v)
                nc.drawLine(l.first, l.second, rr.first, rr.second, strokePaint)
            }

            // 6. PERSPECTIVE-MAPPED HD ALBUM BOOKLET ARTWORK
            val artTL = facePt(0.112f, 0.028f)
            val artTR = facePt(0.972f, 0.028f)
            val artBR = facePt(0.972f, 0.972f)
            val artBL = facePt(0.112f, 0.972f)

            if (bitmap != null && !bitmap.isRecycled) {
                val bw = bitmap.width.toFloat()
                val bh = bitmap.height.toFloat()
                polyMatrix.reset()
                polyMatrix.setPolyToPoly(
                    floatArrayOf(0f, 0f, bw, 0f, bw, bh, 0f, bh),
                    0,
                    floatArrayOf(
                        artTL.first, artTL.second,
                        artTR.first, artTR.second,
                        artBR.first, artBR.second,
                        artBL.first, artBL.second,
                    ),
                    0,
                    4,
                )
                nc.drawBitmap(bitmap, polyMatrix, bmpPaint)
            } else {
                fillPaint.color = android.graphics.Color.argb(255, 52, 58, 68)
                quad(nc, fillPaint, artTL.first, artTL.second, artTR.first, artTR.second, artBR.first, artBR.second, artBL.first, artBL.second)
            }

            // 7. Diagonal glossy clear-acrylic lid reflection sheen
            val gTL = facePt(0.11f, 0.03f)
            val gTR = facePt(0.60f, 0.03f)
            val gBR = facePt(0.28f, 0.97f)
            val gBL = facePt(0.11f, 0.62f)
            fillPaint.color = android.graphics.Color.argb(28, 255, 255, 255)
            quad(nc, fillPaint, gTL.first, gTL.second, gTR.first, gTR.second, gBR.first, gBR.second, gBL.first, gBL.second)

            // 8. Crisp crystal acrylic outer & inner bevel highlights
            strokePaint.color = android.graphics.Color.argb(if (isFocused) 235 else 180, 238, 244, 250)
            strokePaint.strokeWidth = if (isFocused) 1.8f else 1.3f
            quad(nc, strokePaint, ftlX, ftlY, ftrX, ftrY, fbrX, fbrY, fblX, fblY)

            strokePaint.color = android.graphics.Color.argb(120, 255, 255, 255)
            strokePaint.strokeWidth = 0.9f
            quad(nc, strokePaint, artTL.first, artTL.second, artTR.first, artTR.second, artBR.first, artBR.second, artBL.first, artBL.second)
        }
    }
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
        val tickCount = 68
        val usableW = size.width - 16.dp.toPx()
        val startX = 8.dp.toPx()
        val baseY = size.height - 3.dp.toPx()
        val maxTickH = size.height * 0.78f
        val minTickH = 4.dp.toPx()

        for (i in 0..tickCount) {
            val f = i.toFloat() / tickCount.toFloat()
            val x = startX + f * usableW
            val dist = abs(f - progress)
            // Exact Image-1 tall smooth Gaussian acoustic wave crest centered on needle!
            val crest = exp(-dist * dist * 105f)
            val tickH = minTickH + (maxTickH - minTickH) * crest + (if (i % 5 == 0) 3.dp.toPx() else 0f)
            val alpha = (0.14f + crest * 0.76f).coerceIn(0.14f, 0.95f)
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = Offset(x, baseY),
                end = Offset(x, baseY - tickH),
                strokeWidth = if (crest > 0.75f) 1.5.dp.toPx() else 0.95.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        val needleX = startX + progress * usableW
        val needleTopY = baseY - maxTickH - 5.dp.toPx()
        drawLine(
            color = Color.White,
            start = Offset(needleX, baseY),
            end = Offset(needleX, needleTopY),
            strokeWidth = 1.6.dp.toPx(),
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
private fun ShelfCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White.copy(alpha = 0.86f),
    iconScale: Float = 1f,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(0x661C2226))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .applePressable(pressedScale = 0.86f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(19.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
    }
}


/**
 * ScreenBench-inspired 3D Perspective Vinyl Cover Flow Stage:
 * True GPU rotationY perspective fan, glossy vinyl reflection, subtle specular bevel,
 * momentum fling & tap-to-focus / tap-center-to-play.
 */
@Composable
private fun CoverFlow3dShelfStage(
    songs: List<Song>,
    scrollPosition: Float,
    onDragDelta: (Float) -> Unit,
    onDragRelease: (Float) -> Unit,
    onTapCard: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val centerIndex = scrollPosition.roundToInt().coerceIn(0, songs.lastIndex)
    val visibleRange = (centerIndex - 4).coerceAtLeast(0)..(centerIndex + 4).coerceAtMost(songs.lastIndex)
    var lastVelCards by remember { mutableStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .pointerInput(songs.size) {
                val dragUnitPx = 220.dp.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { lastVelCards = 0f },
                    onDragEnd = { onDragRelease(lastVelCards) },
                    onDragCancel = { onDragRelease(0f) },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val delta = -dragAmount / dragUnitPx
                        lastVelCards = delta * 14f
                        onDragDelta(delta)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val cardSize = (minOf(maxWidth, maxHeight) * 0.62f).coerceIn(210.dp, 290.dp)
        val stepPx = with(density) { (cardSize * 0.54f).toPx() }
        val shape = RoundedCornerShape(24.dp)

        // Draw outer cards first, center focused card last for crisp z-sorting
        val drawOrder = visibleRange.sortedByDescending { abs(it - scrollPosition) }
        drawOrder.forEach { idx ->
            val song = songs[idx]
            val delta = idx - scrollPosition
            val ad = abs(delta)
            val tx = delta * stepPx
            val rotY = (-delta * 34f).coerceIn(-56f, 56f)
            val scale = (1.02f - ad * 0.16f).coerceIn(0.62f, 1.02f)
            val alphaVal = (1f - ad * 0.24f).coerceIn(0.18f, 1f)
            val depthBlur = if (ad > 0.6f) ((ad - 0.6f) * 2.2f).coerceAtMost(5.5f).dp else 0.dp

            Box(
                modifier = Modifier
                    .zIndex(100f - ad * 10f)
                    .size(cardSize)
                    .graphicsLayer {
                        translationX = tx
                        rotationY = rotY
                        scaleX = scale
                        scaleY = scale
                        alpha = alphaVal
                        cameraDistance = 14f * density.density
                    }
                    .then(if (depthBlur > 0.dp) Modifier.blur(depthBlur, BlurredEdgeTreatment.Unbounded) else Modifier)
                    .shadow(
                        elevation = if (ad < 0.45f) 28.dp else 10.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                    )
                    .clip(shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onTapCard(idx) },
                    ),
            ) {
                OnduneArtwork(
                    url = song.coverUrl,
                    contentDescription = song.title,
                    shape = shape,
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxSize(),
                )
                // Glossy diagonal studio sheen & bevel border
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (ad < 0.45f) 0.20f else 0.08f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.18f),
                                )
                            )
                        )
                        .border(
                            width = if (ad < 0.45f) 1.2.dp else 0.7.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = if (ad < 0.45f) 0.78f else 0.26f),
                                    Color.White.copy(alpha = 0.12f),
                                    Color.White.copy(alpha = 0.34f),
                                )
                            ),
                            shape = shape,
                        ),
                )
            }
        }
    }
}
