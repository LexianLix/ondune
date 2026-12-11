package app.ondune.music.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class OndunePalette(
    val isDark: Boolean,
    val accent: Color,
    val accentSoft: Color,
    val primaryButtonBg: Color,
    val primaryButtonFg: Color,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassSurface: Color,
    val glassPillActive: Color,
    val glassBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
)

private val DarkOndunePalette = OndunePalette(
    isDark = true,
    accent = Color(0xFFFF375F),
    accentSoft = Color(0x33FF375F),
    primaryButtonBg = Color(0xFFF6F5F2),
    primaryButtonFg = Color(0xFF0A0B10),
    background = Color(0xFF07080D),
    surface = Color(0xFF12141E),
    surfaceElevated = Color(0xFF1B1E2B),
    glassSurface = Color(0xAD141722),
    glassPillActive = Color(0x34FFFFFF),
    glassBorder = Color(0x2EFFFFFF),
    textPrimary = Color(0xFFF6F5F2),
    textSecondary = Color(0xFFA0A4B5),
    textTertiary = Color(0xFF686D7F),
    divider = Color(0x1AFFFFFF),
)

private val LightOndunePalette = OndunePalette(
    isDark = false,
    accent = Color(0xFFFA2D48),
    accentSoft = Color(0x1FFA2D48),
    primaryButtonBg = Color(0xFF15161B),
    primaryButtonFg = Color(0xFFF6F5F2),
    background = Color(0xFFF6F5F2),
    surface = Color(0xFFFDFCFA),
    surfaceElevated = Color(0xFFEEECE7),
    glassSurface = Color(0xD4FDFCFA),
    glassPillActive = Color(0x16000000),
    glassBorder = Color(0x1A15161B),
    textPrimary = Color(0xFF15161B),
    textSecondary = Color(0xFF60636F),
    textTertiary = Color(0xFF9699A6),
    divider = Color(0x1415161B),
)

val LocalOndunePalette = staticCompositionLocalOf { LightOndunePalette }

private val OnduneDarkScheme = darkColorScheme(
    primary = Color(0xFFFF375F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF42101D),
    onPrimaryContainer = Color(0xFFFFD9E0),
    secondary = Color(0xFF34D399),
    onSecondary = Color.Black,
    background = Color(0xFF07080D),
    onBackground = Color(0xFFF6F5F2),
    surface = Color(0xFF12141E),
    onSurface = Color(0xFFF6F5F2),
    surfaceVariant = Color(0xFF1B1E2B),
    onSurfaceVariant = Color(0xFFA0A4B5),
    outline = Color(0x2EFFFFFF),
)

private val OnduneLightScheme = lightColorScheme(
    primary = Color(0xFFFA2D48),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4E8),
    onPrimaryContainer = Color(0xFF5D0016),
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    background = Color(0xFFF6F5F2),
    onBackground = Color(0xFF15161B),
    surface = Color(0xFFFDFCFA),
    onSurface = Color(0xFF15161B),
    surfaceVariant = Color(0xFFEEECE7),
    onSurfaceVariant = Color(0xFF60636F),
    outline = Color(0x1A15161B),
)

private val OnduneTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.9).sp,
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.1.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.25.sp,
    ),
)

@Composable
fun OnduneTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }
    val palette = if (isDark) DarkOndunePalette else LightOndunePalette
    CompositionLocalProvider(LocalOndunePalette provides palette) {
        MaterialTheme(
            colorScheme = if (isDark) OnduneDarkScheme else OnduneLightScheme,
            typography = OnduneTypography,
            content = content,
        )
    }
}

object OnduneColors {
    val current: OndunePalette
        @Composable get() = LocalOndunePalette.current
}
