package app.ondune.music.ui.graphics

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.Song
import app.ondune.music.core.model.VipType
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.artistLine
import app.ondune.music.ui.theme.shortLabel
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade

@Composable
fun OnduneArtwork(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    borderWidth: Dp = 0.5.dp,
    borderColor: Color = Color.White.copy(alpha = 0.14f),
) {
    val palette = OnduneColors.current
    val context = LocalContext.current
    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.surfaceElevated)
            .border(borderWidth, borderColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNullOrBlank()) {
            ArtworkFallback()
        } else {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(url)
                    .crossfade(260)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { ShimmerBox(Modifier.fillMaxSize()) },
                error = { ArtworkFallback() },
            )
        }
    }
}

@Composable
private fun ArtworkFallback() {
    val palette = OnduneColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        palette.accent.copy(alpha = 0.28f),
                        palette.surfaceElevated,
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = palette.textSecondary.copy(alpha = 0.65f),
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val palette = OnduneColors.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerShift",
    )
    val base = palette.surfaceElevated
    val highlight = if (palette.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.65f)
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(base, highlight, base),
                start = Offset(shift, 0f),
                end = Offset(shift + 320f, 240f),
            )
        )
    )
}

@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    color: Color = Color.White,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val h1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "eq1",
    )
    val h2 by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(tween(340), RepeatMode.Reverse),
        label = "eq2",
    )
    val h3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
        label = "eq3",
    )

    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        val bars = if (isPlaying) listOf(h1, h2, h3) else listOf(0.32f, 0.56f, 0.28f)
        bars.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(2.6.dp)
                    .height(14.dp * fraction)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

@Composable
fun QualityBadge(
    quality: AudioQuality,
    modifier: Modifier = Modifier,
    tint: Color = OnduneColors.current.textSecondary,
    backgroundColor: Color = OnduneColors.current.surfaceElevated,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(backgroundColor)
            .border(0.5.dp, tint.copy(alpha = 0.3f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = quality.shortLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
fun EditorialSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onActionClick: (() -> Unit)? = null,
    actionLabel: String? = null,
) {
    val palette = OnduneColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onActionClick != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .applePressable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!actionLabel.isNullOrBlank()) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = actionLabel ?: "更多",
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun SourceBadge(
    source: app.ondune.music.core.model.AudioSource,
    modifier: Modifier = Modifier,
) {
    val tint = when (source) {
        app.ondune.music.core.model.AudioSource.QQ_MUSIC -> Color(0xFF10B981)
        app.ondune.music.core.model.AudioSource.NETEASE -> Color(0xFFEF4444)
        app.ondune.music.core.model.AudioSource.KUGOU -> Color(0xFF3B82F6)
        app.ondune.music.core.model.AudioSource.KUWO -> Color(0xFFF59E0B)
        app.ondune.music.core.model.AudioSource.XIMALAYA -> Color(0xFFF97316)
        app.ondune.music.core.model.AudioSource.PODCAST_RSS -> Color(0xFFA855F7)
        app.ondune.music.core.model.AudioSource.LOCAL -> Color(0xFF6366F1)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(0.5.dp, tint.copy(alpha = 0.36f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = source.badge,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold),
            color = tint,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongListRow(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    trackNumber: Int? = null,
    showCover: Boolean = true,
    showSourceBadge: Boolean = song.source != app.ondune.music.core.model.AudioSource.QQ_MUSIC,
) {
    val palette = OnduneColors.current
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onMoreClick()
                },
            )
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (trackNumber != null) {
            Box(
                modifier = Modifier.width(28.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (isCurrent) {
                    AnimatedEqualizerBars(isPlaying = isPlaying, color = palette.accent)
                } else {
                    Text(
                        text = trackNumber.toString(),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = palette.textSecondary,
                    )
                }
            }
        }
        if (showCover) {
            Box(modifier = Modifier.size(50.dp)) {
                OnduneArtwork(
                    url = song.coverUrl,
                    contentDescription = song.title,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(10.dp),
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedEqualizerBars(isPlaying = isPlaying, color = Color.White)
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isCurrent) palette.accent else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (song.isLiked) {
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = palette.accent.copy(alpha = 0.85f),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showSourceBadge) {
                    SourceBadge(source = song.source)
                }
                val topQuality = song.availableQualities.maxByOrNull { it.ordinal }
                if (topQuality != null && topQuality.ordinal >= AudioQuality.SQ_FLAC.ordinal) {
                    QualityBadge(
                        quality = topQuality,
                        tint = if (topQuality == AudioQuality.MASTER) Color(0xFFE9B949) else palette.textSecondary,
                    )
                }
                if (song.vipType == VipType.VIP) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.accentSoft)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "VIP",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = palette.accent,
                        )
                    }
                }
                Text(
                    text = song.artistLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onMoreClick, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "更多操作",
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun SquareCoverCard(
    title: String,
    subtitle: String?,
    coverUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 152.dp,
    isCircle: Boolean = false,
) {
    val palette = OnduneColors.current
    Column(
        modifier = modifier
            .width(size)
            .applePressable(pressedScale = 0.95f, onClick = onClick),
        horizontalAlignment = if (isCircle) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        OnduneArtwork(
            url = coverUrl,
            contentDescription = title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            shape = if (isCircle) CircleShape else RoundedCornerShape(14.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
