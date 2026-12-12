package com.xrtm8.atharmotion.ui.theme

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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.xrtm8.atharmotion.R

object StudioColors {
    // Neutral Obsidian Surfaces (True Pro Studio Dark)
    val AmoledBlack = Color(0xFF09090B)
    val StudioBackground = Color(0xFF0E0E11)
    val StudioSurface = Color(0xFF141418)
    val StudioSurfaceElevated = Color(0xFF1D1D23)
    val StudioSurfaceActive = Color(0xFF27272F)

    // Clean Light Studio Surfaces
    val AmoledWhite = Color(0xFFF8F8FA)
    val WhiteSurface = Color(0xFFFFFFFF)
    val WhiteSurfaceElevated = Color(0xFFF0F1F5)
    val WhiteSurfaceActive = Color(0xFFE4E6ED)

    // Typography Hierarchy
    val PureWhite = Color(0xFFF4F4F6)
    val MutedWhite = Color(0xFF9E9FA9)
    val SubtleGray = Color(0xFF747682)

    val DarkText = Color(0xFF111115)
    val DarkTextMuted = Color(0xFF5C5F6B)
    val DarkTextSubtle = Color(0xFF787B87)

    // Refined Crimson-Burgundy Accent (Reserved for primary CTAs & active states)
    val BurgundyAccent = Color(0xFFB8254E)
    val BurgundyTextDark = Color(0xFFE5688B)
    val BurgundyDeep = Color(0xFF8C1938)
    val BurgundyWarm = Color(0xFFA01E43)
    val BurgundyMuted = Color(0x22B8254E)
    val BurgundyMutedLight = Color(0x148C1938)
    val BurgundyBorderActive = Color(0x80E5688B)
    val BurgundyBorderActiveLight = Color(0x668C1938)
    val BurgundyGlow = Color(0xFF171114)

    // Subtle Hairline Borders & Glass
    val StudioBorder = Color(0x0FFFFFFF)
    val StudioBorderSubtle = Color(0x1AFFFFFF)
    val WhiteBorder = Color(0x0F000000)
    val WhiteBorderSubtle = Color(0x18000000)
    val GlassBackground = Color(0xE6101014)
    val GlassBackgroundWhite = Color(0xF5FFFFFF)

    // Functional Status
    val Success = Color(0xFF30D158)
    val SuccessLight = Color(0xFF15803D)
    val Warning = Color(0xFFF59E0B)
    val WarningLight = Color(0xFFB45309)
    val Danger = Color(0xFFE02447)
    val DangerLight = Color(0xFFB91C1C)
}

@Immutable
data class StudioPalette(
    val isLight: Boolean,
    val canvas: Color,
    val recessed: Color,
    val surface: Color,
    val elevated: Color,
    val active: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentFill: Color,
    val accentInk: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val border: Color,
    val borderActive: Color,
    val glass: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
)

private val DarkPalette = StudioPalette(
    isLight = false,
    canvas = StudioColors.AmoledBlack,
    recessed = StudioColors.StudioBackground,
    surface = StudioColors.StudioSurface,
    elevated = StudioColors.StudioSurfaceElevated,
    active = StudioColors.StudioSurfaceActive,
    textPrimary = StudioColors.PureWhite,
    textSecondary = StudioColors.MutedWhite,
    textMuted = StudioColors.SubtleGray,
    accentFill = StudioColors.BurgundyAccent,
    accentInk = StudioColors.BurgundyTextDark,
    accentSoft = StudioColors.BurgundyMuted,
    onAccent = StudioColors.PureWhite,
    border = StudioColors.StudioBorder,
    borderActive = StudioColors.BurgundyBorderActive,
    glass = StudioColors.GlassBackground,
    success = StudioColors.Success,
    warning = StudioColors.Warning,
    danger = StudioColors.Danger,
)

private val LightPalette = StudioPalette(
    isLight = true,
    canvas = StudioColors.AmoledWhite,
    recessed = StudioColors.WhiteSurface,
    surface = StudioColors.WhiteSurface,
    elevated = StudioColors.WhiteSurfaceElevated,
    active = StudioColors.WhiteSurfaceActive,
    textPrimary = StudioColors.DarkText,
    textSecondary = StudioColors.DarkTextMuted,
    textMuted = StudioColors.DarkTextSubtle,
    accentFill = StudioColors.BurgundyDeep,
    accentInk = StudioColors.BurgundyDeep,
    accentSoft = StudioColors.BurgundyMutedLight,
    onAccent = StudioColors.AmoledWhite,
    border = StudioColors.WhiteBorder,
    borderActive = StudioColors.BurgundyBorderActiveLight,
    glass = StudioColors.GlassBackgroundWhite,
    success = StudioColors.SuccessLight,
    warning = StudioColors.WarningLight,
    danger = StudioColors.DangerLight,
)

val LocalAmoledWhite = staticCompositionLocalOf { false }
val LocalStudioPalette = staticCompositionLocalOf { DarkPalette }

val StudioFontFamily = FontFamily(
    Font(R.font.tajawal_regular, FontWeight.Normal),
    Font(R.font.tajawal_medium, FontWeight.Medium),
    Font(R.font.tajawal_bold, FontWeight.SemiBold),
    Font(R.font.tajawal_bold, FontWeight.Bold),
)

private val DarkStudioColorScheme = darkColorScheme(
    primary = StudioColors.BurgundyAccent,
    secondary = StudioColors.BurgundyWarm,
    background = StudioColors.AmoledBlack,
    surface = StudioColors.StudioSurface,
    surfaceVariant = StudioColors.StudioSurfaceElevated,
    onPrimary = StudioColors.PureWhite,
    onSecondary = StudioColors.PureWhite,
    onBackground = StudioColors.PureWhite,
    onSurface = StudioColors.PureWhite,
    onSurfaceVariant = StudioColors.MutedWhite,
    outline = StudioColors.StudioBorder,
    error = StudioColors.Danger,
)

private val LightStudioColorScheme = lightColorScheme(
    primary = StudioColors.BurgundyDeep,
    secondary = StudioColors.BurgundyWarm,
    background = StudioColors.AmoledWhite,
    surface = StudioColors.WhiteSurface,
    surfaceVariant = StudioColors.WhiteSurfaceElevated,
    onPrimary = StudioColors.AmoledWhite,
    onSecondary = StudioColors.AmoledWhite,
    onBackground = StudioColors.DarkText,
    onSurface = StudioColors.DarkText,
    onSurfaceVariant = StudioColors.DarkTextMuted,
    outline = StudioColors.WhiteBorder,
    error = StudioColors.DangerLight,
)

private fun studioTypography(isAmoledWhite: Boolean): Typography {
    val primary = if (isAmoledWhite) StudioColors.DarkText else StudioColors.PureWhite
    val secondary = if (isAmoledWhite) StudioColors.DarkTextMuted else StudioColors.MutedWhite
    return Typography(
        displayLarge = TextStyle(fontFamily = StudioFontFamily, fontSize = 36.sp, fontWeight = FontWeight.Bold, lineHeight = 46.sp, color = primary),
        displayMedium = TextStyle(fontFamily = StudioFontFamily, fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 40.sp, color = primary),
        displaySmall = TextStyle(fontFamily = StudioFontFamily, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp, color = primary),
        headlineLarge = TextStyle(fontFamily = StudioFontFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp, color = primary),
        headlineMedium = TextStyle(fontFamily = StudioFontFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp, color = primary),
        headlineSmall = TextStyle(fontFamily = StudioFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 25.sp, color = primary),
        titleLarge = TextStyle(fontFamily = StudioFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp, color = primary),
        titleMedium = TextStyle(fontFamily = StudioFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp, color = primary),
        titleSmall = TextStyle(fontFamily = StudioFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp, color = primary),
        bodyLarge = TextStyle(fontFamily = StudioFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp, color = primary),
        bodyMedium = TextStyle(fontFamily = StudioFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp, color = primary),
        bodySmall = TextStyle(fontFamily = StudioFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 17.sp, color = secondary),
        labelLarge = TextStyle(fontFamily = StudioFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp, color = primary, fontFeatureSettings = "tnum"),
        labelMedium = TextStyle(fontFamily = StudioFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp, color = primary, fontFeatureSettings = "tnum"),
        labelSmall = TextStyle(fontFamily = StudioFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 14.sp, color = secondary, fontFeatureSettings = "tnum"),
    )
}

@Composable
fun UpscaleStudioTheme(
    isAmoledWhite: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = if (isAmoledWhite) LightPalette else DarkPalette
    CompositionLocalProvider(
        LocalAmoledWhite provides isAmoledWhite,
        LocalStudioPalette provides palette,
    ) {
        MaterialTheme(
            colorScheme = if (isAmoledWhite) LightStudioColorScheme else DarkStudioColorScheme,
            typography = studioTypography(isAmoledWhite),
            content = content,
        )
    }
}
