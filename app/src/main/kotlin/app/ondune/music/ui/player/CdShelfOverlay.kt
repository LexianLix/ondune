package app.ondune.music.ui.player

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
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
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.graphics.rememberArtworkAtmosphere
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Full-screen 3D Transparent Acrylic CD Jewel-Case Shelf (Image 1).
 *
 * Highlights:
 * - Diagonal receding perspective ribbon of physical acrylic CD jewel cases (ribbed clear left spine,
 *   beveled glass edges, specular glare, square album cover booklet)
 * - Real optical Depth-of-Field blur on outer foreground & far-background cases while the focused
 *   center CD pops forward razor-sharp
 * - Interactive vertical tick ruler scrubber with luminous wave crest + direct 3D swipe with inertia
 * - Prominent "帮我挑一首" roulette button with spring spin + immediate playback
 * - Supports both wide Landscape (cinema framing) and Portrait one-handed browsing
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
        enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260)),
        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.97f, animationSpec = tween(180)),
    ) {
        BackHandler(enabled = visible, onBack = onDismiss)

        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        val scrollPosition = remember { Animatable(0f) }
        var lastHapticIndex by remember { mutableIntStateOf(0) }
        var showSourcePicker by remember { mutableStateOf(false) }

        // Keep scroll position clamped when song source changes, and auto-focus currently playing song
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

        // Subtle atmospheric backdrop tinted softly by the focused CD's album cover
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
                // Exciting roulette spin smoothly decelerating into the chosen CD!
                scrollPosition.animateTo(
                    targetValue = pick.toFloat(),
                    animationSpec = tween(durationMillis = 780, easing = FastOutSlowInEasing),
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
            // Sleek matte slate studio gradient (faithful to Image 1's clean dark architectural backdrop!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.0f to tintColor.copy(alpha = 0.22f),
                            0.55f to Color(0xFF282D32).copy(alpha = 0.90f),
                            1.0f to Color(0xFF14171A),
                        ),
                    ),
            )

            // 3D Diagonal Receding CD Jewel-Case Stage (fills the entire middle stage)
            if (loading && songs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White.copy(alpha = 0.85f), strokeWidth = 2.5.dp)
                }
            } else if (songs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "当前唱片架暂无曲目",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "点击右下角切换数据源",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.52f),
                        )
                    }
                }
            } else {
                DiagonalCdJewelCarousel(
                    songs = songs,
                    scrollPosition = scrollPosition.value,
                    isLandscape = isLandscape,
                    currentSongMid = currentSongMid,
                    isPlaying = isPlaying,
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
                    onDragRelease = { velocityCardsPerSec ->
                        val projected = (scrollPosition.value + velocityCardsPerSec * 0.16f)
                            .roundToInt()
                            .coerceIn(0, songs.lastIndex)
                        snapToIndex(projected)
                    },
                    onTapCard = { idx ->
                        if (idx == focusedIndex) {
                            val tappedSong = songs[idx]
                            val alreadyPlaying = tappedSong.mid == currentSongMid && isPlaying
                            onPlaySongFromShelf(songs, idx, alreadyPlaying)
                        } else {
                            snapToIndex(idx, playAfter = false)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // TOP HUD (Search left · Title/Subtitle center · Close/Exit right)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = if (isLandscape) 10.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ShelfGlassCircleIcon(
                    icon = Icons.Rounded.Search,
                    contentDescription = "搜索",
                    onClick = {
                        onDismiss()
                        onOpenSearch()
                    },
                )

                // Centered Focused Song Title + Artist · Album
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
                                text = song?.title ?: "唱片架漫游",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.2.sp,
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
                                color = Color.White.copy(alpha = 0.64f),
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
                    onClick = onDismiss,
                )
            }

            // BOTTOM HUD (Fine Vertical Tick Ruler Scrubber + ♥ + "帮我挑一首" + Filter)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = if (isLandscape) 10.dp else 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Optional inline floating source selector drawer
                AnimatedVisibility(visible = showSourcePicker) {
                    Row(
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC1B1E24))
                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .padding(horizontal = 6.dp, vertical = 5.dp),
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
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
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

                // Vertical Tick Ruler Scrubber (faithful to Image 1's luminous acoustic ruler!)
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
                        onScrubEnd = {
                            snapToIndex(scrollPosition.value.roundToInt())
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isLandscape) 42.dp else 50.dp),
                    )
                }

                Spacer(Modifier.height(if (isLandscape) 8.dp else 12.dp))

                // Action Row: ♥  |  [🔀 帮我挑一首]  |  ≡
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    val liked = focusedSong != null && isSongLiked(focusedSong)
                    ShelfGlassCircleIcon(
                        icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "喜欢",
                        tint = if (liked) Color(0xFFFF4D6D) else Color.White.copy(alpha = 0.86f),
                        onClick = { focusedSong?.let(onToggleLike) },
                    )

                    // Signature frosted white-lavender pill button: "帮我挑一首"
                    Row(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE6ECFF).copy(alpha = 0.92f))
                            .applePressable(pressedScale = 0.93f, onClick = ::pickRandomForMe)
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = Color(0xFF1A1E26),
                            modifier = Modifier.size(18.dp),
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
                        contentDescription = "切换唱片架来源",
                        tint = if (showSourcePicker) Color.White else Color.White.copy(alpha = 0.86f),
                        onClick = { showSourcePicker = !showSourcePicker },
                    )
                }
            }
        }
    }
}

/**
 * 3D Diagonal Receding Stack of Transparent Acrylic CD Jewel Cases with real optical Depth-of-Field blur.
 */
@Composable
private fun DiagonalCdJewelCarousel(
    songs: List<Song>,
    scrollPosition: Float,
    isLandscape: Boolean,
    currentSongMid: String?,
    isPlaying: Boolean,
    onDragDelta: (Float) -> Unit,
    onDragRelease: (Float) -> Unit,
    onTapCard: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier.pointerInput(songs.size, isLandscape) {
            var lastDrag = 0f
            val pxPerCard = if (isLandscape) 128f else 140f
            detectHorizontalDragGestures(
                onDragStart = { lastDrag = 0f },
                onDragEnd = { onDragRelease(-lastDrag * 12f / pxPerCard) },
                onDragCancel = { onDragRelease(0f) },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    lastDrag = dragAmount
                    // Drag left -> advance to next CD (+delta); drag right -> previous CD (-delta)
                    onDragDelta(-dragAmount / pxPerCard)
                },
            )
        },
        contentAlignment = Alignment.Center,
    ) {
        val stageW = maxWidth
        val stageH = maxHeight
        val baseCaseSize: Dp = if (isLandscape) {
            minOf(stageH * 0.56f, stageW * 0.28f).coerceIn(155.dp, 235.dp)
        } else {
            minOf(stageW * 0.64f, stageH * 0.34f).coerceIn(185.dp, 255.dp)
        }
        val basePx = with(density) { baseCaseSize.toPx() }

        val centerIdx = scrollPosition.roundToInt().coerceIn(0, songs.lastIndex)
        val startIdx = (centerIdx - 7).coerceAtLeast(0)
        val endIdx = (centerIdx + 7).coerceAtMost(songs.lastIndex)

        // Draw back-to-front (far top-right -> center -> near bottom-left) so overlapping edges layer naturally!
        for (idx in endIdx downTo startIdx) {
            val delta = idx - scrollPosition // 0 = focused center; >0 = recedes up-right; <0 = comes forward down-left
            val absDelta = abs(delta)
            if (absDelta > 7.5f) continue

            // Diagonal receding spacing (faithful to Image 1's iconic bottom-left -> top-right ribbon!)
            val stepX = basePx * (if (isLandscape) 0.255f else 0.195f)
            val stepY = basePx * (if (isLandscape) -0.118f else -0.145f)

            // Focus pop-out: the selected CD glides slightly forward/right out of the stack!
            val focusFactor = exp(-absDelta * absDelta * 3.8f)
            val popOutX = focusFactor * basePx * (if (isLandscape) 0.20f else 0.14f)
            val popOutY = focusFactor * basePx * (if (isLandscape) 0.08f else 0.06f)

            val tx = delta * stepX + popOutX
            val ty = delta * stepY + popOutY

            // Perspective scale: foreground-left slightly larger, background-right tapering off
            val scale = (1.0f - delta * 0.048f + focusFactor * 0.05f).coerceIn(0.56f, 1.24f)

            // Crisp 3D angled jewel-case perspective (showing ribbed left spine + angled cover!)
            val rotY = (28f - focusFactor * 4f + delta * 0.6f).coerceIn(18f, 36f)

            // Real optical Depth-of-Field blur: focused CD is razor-sharp, far foreground/background soften into bokeh!
            val dofBlurDp = if (absDelta <= 0.72f) {
                0.dp
            } else {
                ((absDelta - 0.72f) * (if (delta < 0f) 2.5f else 1.55f)).coerceIn(0f, 12f).dp
            }

            val cardAlpha = (1f - (absDelta - 5.0f).coerceAtLeast(0f) * 0.35f).coerceIn(0.18f, 1f)
            // Z-order: nearer (lower delta) sits in front of farther (higher delta), with focused card cleanly elevated
            val zOrder = -delta * 2f + focusFactor * 1.4f

            val song = songs[idx]
            val isCurrentPlaying = song.mid == currentSongMid && isPlaying

            PhysicalCdJewelCase(
                song = song,
                caseSize = baseCaseSize,
                isFocused = absDelta < 0.45f,
                isCurrentPlaying = isCurrentPlaying,
                onClick = { onTapCard(idx) },
                modifier = Modifier
                    .zIndex(zOrder)
                    .graphicsLayer {
                        translationX = tx
                        translationY = ty
                        scaleX = scale
                        scaleY = scale
                        rotationY = rotY
                        cameraDistance = 18f * density.density
                        alpha = cardAlpha
                    }
                    .then(if (dofBlurDp > 0.2.dp) Modifier.blur(dofBlurDp) else Modifier),
            )
        }
    }
}

/**
 * Physical transparent acrylic CD Jewel Case with:
 * - Translucent vertical ribbed left spine (authentic CD tray hinge ribs!)
 * - Crystal-clear outer plastic frame & beveled specular edge highlights
 * - High-res album cover art inside + subtle diagonal acrylic reflection sheen
 */
@Composable
private fun PhysicalCdJewelCase(
    song: Song,
    caseSize: Dp,
    isFocused: Boolean,
    isCurrentPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val caseWidth = caseSize * 1.11f // Classic 142mm x 125mm CD jewel case aspect ratio!
    val caseShape = RoundedCornerShape(4.dp)

    Box(
        modifier = modifier
            .size(width = caseWidth, height = caseSize)
            .clip(caseShape)
            .background(Color(0x52D8E0EA))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        // Outer metallic/acrylic tray shadow & crystal housing frame
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
        ) {
            // LEFT: Iconic Transparent Ribbed CD Spine Hinge (~10.5% width)
            Box(
                modifier = Modifier
                    .weight(0.105f)
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xCC242830),
                                Color(0x99424956),
                                Color(0xCC1E2229),
                            ),
                        ),
                    ),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Authentic horizontal molded grip ribs along the clear plastic spine!
                    val ribCount = 22
                    val spacing = size.height / ribCount
                    for (i in 1 until ribCount) {
                        val y = i * spacing
                        drawLine(
                            color = Color.White.copy(alpha = 0.28f),
                            start = Offset(2.dp.toPx(), y),
                            end = Offset(size.width - 2.dp.toPx(), y),
                            strokeWidth = 0.85.dp.toPx(),
                        )
                    }
                    // Inner vertical clear acrylic hinge seam
                    drawLine(
                        color = Color.White.copy(alpha = 0.48f),
                        start = Offset(size.width - 1.dp.toPx(), 0f),
                        end = Offset(size.width - 1.dp.toPx(), size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }

            // RIGHT: Crisp Square Album Cover Booklet inside clear plastic lid
            Box(
                modifier = Modifier
                    .weight(0.895f)
                    .fillMaxSize()
                    .background(Color(0xFF15181E)),
            ) {
                OnduneArtwork(
                    url = song.coverUrl,
                    contentDescription = song.title,
                    shape = RoundedCornerShape(1.5.dp),
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxSize(),
                )

                // Subtle crystal acrylic lid specular reflection & booklet tab notches
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.linearGradient(
                            0.0f to Color.White.copy(alpha = 0.24f),
                            0.28f to Color.White.copy(alpha = 0.05f),
                            0.55f to Color.Transparent,
                            0.85f to Color.Black.copy(alpha = 0.08f),
                            1.0f to Color.White.copy(alpha = 0.14f),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height),
                        ),
                    )
                    // Classic top & bottom booklet retainer tabs on the clear plastic jewel cover
                    val tabW = size.width * 0.14f
                    val tabH = 2.5.dp.toPx()
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.36f),
                        topLeft = Offset(size.width * 0.43f, 2.dp.toPx()),
                        size = Size(tabW, tabH),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.30f),
                        topLeft = Offset(size.width * 0.43f, size.height - 4.5.dp.toPx()),
                        size = Size(tabW, tabH),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }

                // Subtle focused play badge on center CD
                if (isFocused && !isCurrentPlaying) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.46f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.32f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "播放",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Outer crystal-clear acrylic rim highlight (beveled plastic shell edges!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isFocused) 0.78f else 0.50f),
                        Color.White.copy(alpha = 0.22f),
                        Color.White.copy(alpha = if (isFocused) 0.62f else 0.36f),
                    ),
                ),
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx()),
            )
            // Inner acrylic thickness bevel line
            drawRoundRect(
                color = Color.White.copy(alpha = 0.20f),
                topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                size = Size(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx()),
                style = Stroke(width = 0.75.dp.toPx()),
            )
        }
    }
}

/**
 * Fine vertical tick ruler scrubber with luminous Gaussian wave crest & glowing indicator needle
 * faithfully inspired by Image 1.
 */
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
        val tickCount = 60
        val usableW = size.width - 16.dp.toPx()
        val startX = 8.dp.toPx()
        val baseY = size.height - 4.dp.toPx()
        val maxTickH = size.height * 0.78f
        val minTickH = 4.dp.toPx()

        for (i in 0..tickCount) {
            val f = i.toFloat() / tickCount.toFloat()
            val x = startX + f * usableW
            val dist = abs(f - progress)
            // Smooth Gaussian acoustic crest centered on active progress!
            val crest = exp(-dist * dist * 120f)
            val tickH = minTickH + (maxTickH - minTickH) * crest + (if (i % 5 == 0) 3.dp.toPx() else 0f)
            val alpha = (0.14f + crest * 0.76f).coerceIn(0.14f, 0.95f)
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = Offset(x, baseY),
                end = Offset(x, baseY - tickH),
                strokeWidth = if (crest > 0.75f) 1.6.dp.toPx() else 1.0.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Luminous indicator needle + glowing pearl dot at exact scroll position
        val needleX = startX + progress * usableW
        val needleTopY = baseY - maxTickH - 4.dp.toPx()
        drawLine(
            color = Color.White,
            start = Offset(needleX, baseY),
            end = Offset(needleX, needleTopY),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = Color.White,
            radius = 2.6.dp.toPx(),
            center = Offset(needleX, needleTopY),
        )
    }
}

@Composable
private fun ShelfGlassCircleIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color = Color.White.copy(alpha = 0.88f),
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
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
            modifier = Modifier.size(20.dp),
        )
    }
}
