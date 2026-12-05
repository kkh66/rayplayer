package com.lkh.rayplayer.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * "Obsidian Optics" palette: OLED-friendly dark cinema surfaces with a single crisp optical-cyan
 * accent and hairline glass borders. Designed for tablet + scrcpy mouse/keyboard control alongside
 * RayNeo AR/VR glasses.
 */
object RayColors {
    // Layered dark surfaces (cool obsidian neutral — never muddy purple)
    val Background = Color(0xFF090B0E)
    val Surface = Color(0xFF101319)
    val SurfaceElevated = Color(0xFF161B24)
    val SurfaceHigher = Color(0xFF1E2532)
    val SurfaceHover = Color(0xFF252D3D)

    // Translucent chrome for overlays & floating HUD
    val ScrimDark = Color(0xCC090B0E)
    val HudGlass = Color(0xC710141C)

    // Crisp hairline borders
    val BorderSubtle = Color(0x14FFFFFF) // 8% white
    val BorderDefault = Color(0x21FFFFFF) // 13% white
    val BorderStrong = Color(0x38FFFFFF) // 22% white

    // Typography hierarchy
    val TextPrimary = Color(0xFFF3F6FA)
    val TextSecondary = Color(0xFF9AA5B8)
    val TextTertiary = Color(0xFF667185)

    // Single primary accent: Optical Cyan
    val Accent = Color(0xFF38BDF8)
    val AccentBright = Color(0xFF7DD3FC)
    val AccentOnFill = Color(0xFF051520)
    val AccentTint = Color(0x2438BDF8) // 14%
    val AccentBorder = Color(0x6638BDF8) // 40%

    // Semantic telemetry colors (strictly for hardware / playback status)
    val Success = Color(0xFF34D399)
    val SuccessTint = Color(0x2234D399)
    val SuccessBorder = Color(0x5934D399)

    val Warning = Color(0xFFFBBF24)
    val WarningTint = Color(0x22FBBF24)
    val WarningBorder = Color(0x59FBBF24)

    val Error = Color(0xFFF87171)
    val ErrorTint = Color(0x24F87171)
    val ErrorBorder = Color(0x66F87171)
}

private val RayDarkColorScheme = darkColorScheme(
    primary = RayColors.Accent,
    onPrimary = RayColors.AccentOnFill,
    primaryContainer = RayColors.AccentTint,
    onPrimaryContainer = RayColors.AccentBright,
    secondary = RayColors.AccentBright,
    onSecondary = RayColors.AccentOnFill,
    secondaryContainer = RayColors.SurfaceHigher,
    onSecondaryContainer = RayColors.TextPrimary,
    background = RayColors.Background,
    onBackground = RayColors.TextPrimary,
    surface = RayColors.Surface,
    onSurface = RayColors.TextPrimary,
    surfaceVariant = RayColors.SurfaceElevated,
    onSurfaceVariant = RayColors.TextSecondary,
    surfaceContainerLowest = RayColors.Background,
    surfaceContainerLow = RayColors.Surface,
    surfaceContainer = RayColors.SurfaceElevated,
    surfaceContainerHigh = RayColors.SurfaceHigher,
    surfaceContainerHighest = RayColors.SurfaceHover,
    outline = RayColors.BorderDefault,
    outlineVariant = RayColors.BorderSubtle,
    error = RayColors.Error,
    onError = Color(0xFF2B0707),
    errorContainer = RayColors.ErrorTint,
    onErrorContainer = RayColors.Error,
)

private val RayTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.15.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
    ),
)

private val RayShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

/** Tabular numerals prevent horizontal jitter on live timecodes, zoom, volume, and depth readouts. */
val TabularNumStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontFeatureSettings = "tnum",
)

@Composable
fun RayPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RayDarkColorScheme,
        typography = RayTypography,
        shapes = RayShapes,
        content = content,
    )
}
