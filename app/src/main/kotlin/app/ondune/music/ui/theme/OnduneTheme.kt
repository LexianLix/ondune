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
    accentSoft = Color(0x2EFF375F),
    primaryButtonBg = Color(0xFFF5F6FA),
    primaryButtonFg = Color(0xFF0E1015),
    background = Color(0xFF090A0F),
    surface = Color(0xFF14151E),
    surfaceElevated = Color(0xFF1D1F2B),
    glassSurface = Color(0xA6161822),
    glassPillActive = Color(0x2EFFFFFF),
    glassBorder = Color(0x28FFFFFF),
    textPrimary = Color(0xFFF6F7FB),
    textSecondary = Color(0xFF9C9FB0),
    textTertiary = Color(0xFF66697A),
    divider = Color(0x16FFFFFF),
)

private val LightOndunePalette = OndunePalette(
    isDark = false,
    accent = Color(0xFFFA2D48),
    accentSoft = Color(0x1FFA2D48),
    primaryButtonBg = Color(0xFF141720),
    primaryButtonFg = Color(0xFFFFFFFF),
    background = Color(0xFFFAFBFC),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF1F2F6),
    glassSurface = Color(0xCCFFFFFF),
    glassPillActive = Color(0x18000000),
    glassBorder = Color(0x18000000),
    textPrimary = Color(0xFF111318),
    textSecondary = Color(0xFF666A77),
    textTertiary = Color(0xFF9A9EAE),
    divider = Color(0x12000000),
)

val LocalOndunePalette = staticCompositionLocalOf { LightOndunePalette }

private val OnduneDarkScheme = darkColorScheme(
    primary = Color(0xFFFF375F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF42101D),
    onPrimaryContainer = Color(0xFFFFD9E0),
    secondary = Color(0xFF34D399),
    onSecondary = Color.Black,
    background = Color(0xFF090A0F),
    onBackground = Color(0xFFF6F7FB),
    surface = Color(0xFF14151E),
    onSurface = Color(0xFFF6F7FB),
    surfaceVariant = Color(0xFF1D1F2B),
    onSurfaceVariant = Color(0xFF9C9FB0),
    outline = Color(0x28FFFFFF),
)

private val OnduneLightScheme = lightColorScheme(
    primary = Color(0xFFFA2D48),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4E8),
    onPrimaryContainer = Color(0xFF5D0016),
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    background = Color(0xFFFAFBFC),
    onBackground = Color(0xFF111318),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111318),
    surfaceVariant = Color(0xFFF1F2F6),
    onSurfaceVariant = Color(0xFF666A77),
    outline = Color(0x18000000),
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
