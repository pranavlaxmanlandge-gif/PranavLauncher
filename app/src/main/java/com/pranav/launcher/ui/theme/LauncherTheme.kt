package com.pranav.launcher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.pranav.launcher.data.LauncherThemeMode
import com.pranav.launcher.data.WallpaperContrastState

@Immutable
data class LauncherPalette(
    val isDark: Boolean,
    val background: Color,
    val scrimBackground: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val notificationDot: Color,
    val danger: Color
)

val LocalLauncherPalette = staticCompositionLocalOf {
    LauncherPalette(
        isDark = true,
        background = Color(0xFF000000),
        scrimBackground = Color(0xAA000000),
        surface = Color(0xFF101318),
        surfaceElevated = Color(0xFF181D24),
        hairline = Color(0xFF232933),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFA0AEC0),
        textMuted = Color(0xFF64748B),
        accent = Color(0xFF38BDF8),
        notificationDot = Color(0xFF38BDF8),
        danger = Color(0xFFF87171)
    )
}

fun paletteFor(
    mode: LauncherThemeMode,
    wallpaperContrast: WallpaperContrastState = WallpaperContrastState()
): LauncherPalette = when (mode) {
    LauncherThemeMode.WALLPAPER_ADAPTIVE -> {
        val rawAccent = wallpaperContrast.accentArgb?.let { Color(it) }
        if (wallpaperContrast.isDarkTextPreferred) {
            val accent = if (rawAccent != null) lerp(rawAccent, Color(0xFF0F172A), 0.3f) else Color(0xFF0284C7)
            LauncherPalette(
                isDark = false,
                background = Color(0xFFF6F7F9),
                scrimBackground = Color(0xB8F8FAFC),
                surface = Color(0xE6FFFFFF),
                surfaceElevated = Color(0xF0EDF1F6),
                hairline = Color(0xFFCBD5E1).copy(alpha = 0.7f),
                textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF334155),
                textMuted = Color(0xFF64748B),
                accent = accent,
                notificationDot = accent,
                danger = Color(0xFFDC2626)
            )
        } else {
            val accent = if (rawAccent != null) lerp(rawAccent, Color.White, 0.25f) else Color(0xFF38BDF8)
            LauncherPalette(
                isDark = true,
                background = Color(0xFF0B0F14),
                scrimBackground = Color(0xA6080B10),
                surface = Color(0xCC121720),
                surfaceElevated = Color(0xE01C2432),
                hairline = Color(0xFFFFFFFF).copy(alpha = 0.14f),
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFFC7D2E0),
                textMuted = Color(0xFF8A9AB0),
                accent = accent,
                notificationDot = accent,
                danger = Color(0xFFF87171)
            )
        }
    }

    LauncherThemeMode.PURE_BLACK -> LauncherPalette(
        isDark = true,
        background = Color(0xFF000000),
        scrimBackground = Color(0xBA000000),
        surface = Color(0xFF0E1116),
        surfaceElevated = Color(0xFF161B22),
        hairline = Color(0xFF242B35),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFA3B1C6),
        textMuted = Color(0xFF64748B),
        accent = Color(0xFF38BDF8),
        notificationDot = Color(0xFF38BDF8),
        danger = Color(0xFFF87171)
    )

    LauncherThemeMode.DARK_SLATE -> LauncherPalette(
        isDark = true,
        background = Color(0xFF0F172A),
        scrimBackground = Color(0xB80F172A),
        surface = Color(0xFF172136),
        surfaceElevated = Color(0xFF1E2B45),
        hairline = Color(0xFF2E3D5C),
        textPrimary = Color(0xFFF1F5F9),
        textSecondary = Color(0xFF9FB0C8),
        textMuted = Color(0xFF6B7F9E),
        accent = Color(0xFF818CF8),
        notificationDot = Color(0xFF818CF8),
        danger = Color(0xFFFB7185)
    )

    LauncherThemeMode.CRISP_LIGHT -> LauncherPalette(
        isDark = false,
        background = Color(0xFFF8FAFC),
        scrimBackground = Color(0xCCF8FAFC),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFF1F5F9),
        hairline = Color(0xFFE2E8F0),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF475569),
        textMuted = Color(0xFF94A3B8),
        accent = Color(0xFF0284C7),
        notificationDot = Color(0xFF0284C7),
        danger = Color(0xFFDC2626)
    )

    LauncherThemeMode.HIGH_CONTRAST -> LauncherPalette(
        isDark = true,
        background = Color(0xFF000000),
        scrimBackground = Color(0xD9000000),
        surface = Color(0xFF141414),
        surfaceElevated = Color(0xFF222222),
        hairline = Color(0xFFFFFFFF).copy(alpha = 0.45f),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFE5E5E5),
        textMuted = Color(0xFFB3B3B3),
        accent = Color(0xFFFFFFFF),
        notificationDot = Color(0xFFFFFFFF),
        danger = Color(0xFFFFFFFF)
    )
}

private fun colorSchemeFor(palette: LauncherPalette): ColorScheme =
    if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = if (palette.accent == Color.White) Color.Black else Color(0xFF06131E),
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.hairline,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.hairline,
            error = palette.danger
        )
    }

private val LauncherTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 52.sp,
        letterSpacing = (-1.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.5.sp
    )
)

@Composable
fun PranavLauncherTheme(
    themeMode: LauncherThemeMode,
    wallpaperContrast: WallpaperContrastState = WallpaperContrastState(),
    content: @Composable () -> Unit
) {
    val palette = paletteFor(themeMode, wallpaperContrast)
    CompositionLocalProvider(LocalLauncherPalette provides palette) {
        MaterialTheme(
            colorScheme = colorSchemeFor(palette),
            typography = LauncherTypography,
            content = content
        )
    }
}
