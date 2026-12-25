package app.ondune.music.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.Song
import java.util.Locale

object OnduneEasing {
    /** Signature Apple / Emil Kowalski strong ease-out: instant start, silky settle */
    val ExpoOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    /** Fluid iOS sheet & navigation push curve */
    val DrawerOut = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    /** Emphasized symmetric glide for on-screen morphs */
    val EmphasizedInOut = CubicBezierEasing(0.76f, 0f, 0.24f, 1f)
}

object OnduneSprings {
    val SheetExpand = spring<Float>(
        dampingRatio = 0.86f,
        stiffness = 390f,
    )
    val CoverLift = spring<Float>(
        dampingRatio = 0.76f,
        stiffness = 340f,
    )
    val Snappy = spring<Float>(
        dampingRatio = 0.82f,
        stiffness = 620f,
    )
    val TabSlide = spring<Float>(
        dampingRatio = 0.80f,
        stiffness = 500f,
    )
    val Bouncy = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = 480f,
    )
    val Gentle = spring<Float>(
        dampingRatio = 0.90f,
        stiffness = 240f,
    )
}

fun Modifier.applePressable(
    pressedScale: Float = 0.96f,
    enableHaptic: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = OnduneSprings.Snappy,
        label = "applePressScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                if (enableHaptic) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
        )
}

val Song.artistLine: String
    get() = artists.joinToString(" / ") { it.name }.ifBlank { album?.title.orEmpty().ifBlank { "未知艺术家" } }

val Song.subtitleLine: String
    get() = buildString {
        append(artistLine)
        val albumTitle = album?.title?.takeIf { it.isNotBlank() && it != title }
        if (albumTitle != null) {
            append(" · ")
            append(albumTitle)
        }
    }

val AudioQuality.shortLabel: String
    get() = when (this) {
        AudioQuality.STANDARD_128 -> "标准"
        AudioQuality.HQ_320 -> "HQ"
        AudioQuality.SQ_FLAC -> "SQ 无损"
        AudioQuality.HIRES -> "Hi-Res"
        AudioQuality.MASTER -> "臻品母带"
    }

val AudioQuality.detailLabel: String
    get() = when (this) {
        AudioQuality.STANDARD_128 -> "标准音质 · 128 kbps"
        AudioQuality.HQ_320 -> "HQ 高品质 · 320 kbps Ogg"
        AudioQuality.SQ_FLAC -> "SQ 无损品质 · FLAC"
        AudioQuality.HIRES -> "Hi-Res 高解析度 · 24bit"
        AudioQuality.MASTER -> "臻品母带 · 超清母带流"
    }

fun formatDurationMs(ms: Long): String {
    val safe = ms.coerceAtLeast(0L) / 1000L
    val hours = safe / 3600L
    val minutes = (safe % 3600L) / 60L
    val seconds = safe % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun Throwable.toFriendlyMessage(): String = when (this) {
    is OnduneException -> kind.toFriendlyMessage(message)
    else -> message?.takeIf { it.isNotBlank() } ?: "请求失败，请稍后重试"
}

fun FailureKind.toFriendlyMessage(detail: String? = null): String {
    val cleanDetail = detail?.takeIf { it.isNotBlank() }
    return when (this) {
        FailureKind.NETWORK -> cleanDetail ?: "网络连接不稳定，请检查网络"
        FailureKind.SIGN_IN_REQUIRED -> cleanDetail ?: "请先登录 QQ 音乐账号"
        FailureKind.SESSION_EXPIRED -> cleanDetail ?: "登录状态已过期，请刷新或重新扫码"
        FailureKind.FORBIDDEN -> cleanDetail ?: "当前账号无权播放该音质或曲目"
        FailureKind.UNAVAILABLE -> cleanDetail ?: "该资源暂不可用"
        FailureKind.INVALID_RESPONSE -> cleanDetail ?: "服务返回数据异常"
        FailureKind.DEVICE -> cleanDetail ?: "当前设备暂不支持该操作"
    }
}
