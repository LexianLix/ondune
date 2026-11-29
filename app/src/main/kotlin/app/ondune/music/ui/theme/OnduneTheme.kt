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
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassSurface: Color,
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
    background = Color(0xFF08080C),
    surface = Color(0xFF13131A),
    surfaceElevated = Color(0xFF1D1D27),
    glassSurface = Color(0x9916161F),
    glassBorder = Color(0x24FFFFFF),
    textPrimary = Color(0xFFF7F7FA),
    textSecondary = Color(0xFFA0A0B0),
    textTertiary = Color(0xFF6B6B7C),
    divider = Color(0x18FFFFFF),
)

private val LightOndunePalette = OndunePalette(
    isDark = false,
    accent = Color(0xFFFA2D48),
    accentSoft = Color(0x22FA2D48),
    background = Color(0xFFF6F6F9),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEEEEF4),
    glassSurface = Color(0xB8FFFFFF),
    glassBorder = Color(0x1F000000),
    textPrimary = Color(0xFF111116),
    textSecondary = Color(0xFF636370),
    textTertiary = Color(0xFF9898A6),
    divider = Color(0x14000000),
)

val LocalOndunePalette = staticCompositionLocalOf { DarkOndunePalette }

private val OnduneDarkScheme = darkColorScheme(
    primary = Color(0xFFFF375F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF42101D),
    onPrimaryContainer = Color(0xFFFFD9E0),
    secondary = Color(0xFFAC8AF8),
    onSecondary = Color.White,
    background = Color(0xFF08080C),
    onBackground = Color(0xFFF7F7FA),
    surface = Color(0xFF13131A),
    onSurface = Color(0xFFF7F7FA),
    surfaceVariant = Color(0xFF1D1D27),
    onSurfaceVariant = Color(0xFFA0A0B0),
    outline = Color(0x24FFFFFF),
)

private val OnduneLightScheme = lightColorScheme(
    primary = Color(0xFFFA2D48),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4E8),
    onPrimaryContainer = Color(0xFF5D0016),
    secondary = Color(0xFF6B4CE6),
    onSecondary = Color.White,
    background = Color(0xFFF6F6F9),
    onBackground = Color(0xFF111116),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111116),
    surfaceVariant = Color(0xFFEEEEF4),
    onSurfaceVariant = Color(0xFF636370),
    outline = Color(0x1F000000),
)

private val OnduneTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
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
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.3.sp,
    ),
)

@Composable
fun OnduneTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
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
