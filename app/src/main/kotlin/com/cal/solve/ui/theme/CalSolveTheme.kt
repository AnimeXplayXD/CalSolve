package com.cal.solve.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Apple-inspired shaded surface palette giving tactile depth to keys and floating glass chrome.
 */
data class CalSolvePalette(
    val isDark: Boolean,
    val background: Color,
    val elevatedSheet: Color,
    val cardSurface: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSoft: Color,
    // Shaded key gradients (top -> bottom)
    val digitTop: Color,
    val digitBottom: Color,
    val digitText: Color,
    val utilityTop: Color,
    val utilityBottom: Color,
    val utilityText: Color,
    val operatorTop: Color,
    val operatorBottom: Color,
    val operatorText: Color,
    val sciTop: Color,
    val sciBottom: Color,
    val sciText: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val specularTop: Color,
    val specularBottom: Color,
    val success: Color,
    val danger: Color,
)

private val DarkPalette = CalSolvePalette(
    isDark = true,
    background = Color(0xFF000000),
    elevatedSheet = Color(0xFF141416),
    cardSurface = Color(0xFF1D1D21),
    hairline = Color(0x1FFFFFFF),
    textPrimary = Color(0xFFF5F5F7),
    textSecondary = Color(0xFF9898A0),
    accent = Color(0xFFFF9F0A),
    accentSoft = Color(0x26FF9F0A),
    digitTop = Color(0xFF3A3A3E),
    digitBottom = Color(0xFF232326),
    digitText = Color(0xFFF5F5F7),
    utilityTop = Color(0xFF6B6B70),
    utilityBottom = Color(0xFF4A4A4F),
    utilityText = Color(0xFFF5F5F7),
    operatorTop = Color(0xFFFFB340),
    operatorBottom = Color(0xFFE07A00),
    operatorText = Color(0xFFFFFFFF),
    sciTop = Color(0xFF28282D),
    sciBottom = Color(0xFF19191D),
    sciText = Color(0xFFE5E5EA),
    glassTop = Color(0xCC2C2C30),
    glassBottom = Color(0xCC1B1B1E),
    specularTop = Color(0x3DFFFFFF),
    specularBottom = Color(0x40000000),
    success = Color(0xFF30D158),
    danger = Color(0xFFFF453A),
)

private val LightPalette = CalSolvePalette(
    isDark = false,
    background = Color(0xFFF2F2F7),
    elevatedSheet = Color(0xFFFFFFFF),
    cardSurface = Color(0xFFFFFFFF),
    hairline = Color(0x18000000),
    textPrimary = Color(0xFF1C1C1E),
    textSecondary = Color(0xFF636366),
    accent = Color(0xFFE87E00),
    accentSoft = Color(0x1FE87E00),
    digitTop = Color(0xFFFFFFFF),
    digitBottom = Color(0xFFE5E5EA),
    digitText = Color(0xFF1C1C1E),
    utilityTop = Color(0xFFDCDCE2),
    utilityBottom = Color(0xFFC2C2CA),
    utilityText = Color(0xFF1C1C1E),
    operatorTop = Color(0xFFFFB340),
    operatorBottom = Color(0xFFE07A00),
    operatorText = Color(0xFFFFFFFF),
    sciTop = Color(0xFFE9E9EE),
    sciBottom = Color(0xFFD6D6DE),
    sciText = Color(0xFF1C1C1E),
    glassTop = Color(0xDDFFFFFF),
    glassBottom = Color(0xDDE5E5EA),
    specularTop = Color(0xCCFFFFFF),
    specularBottom = Color(0x22000000),
    success = Color(0xFF248A3D),
    danger = Color(0xFFD70015),
)

val LocalCalSolvePalette = staticCompositionLocalOf { DarkPalette }

private val CalSolveTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 62.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-2.0).sp,
        fontFeatureSettings = "tnum",
    ),
    displayMedium = TextStyle(
        fontSize = 44.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun CalSolveTheme(
    darkTheme: Boolean = true.takeIf { isSystemInDarkTheme() } ?: true,
    content: @Composable () -> Unit,
) {
    // Default to OLED obsidian dark aesthetic matching the matte Apple-inspired hardware feel;
    // follows light theme cleanly when the user switches the system theme to light.
    val palette = if (darkTheme) DarkPalette else LightPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            background = palette.background,
            surface = palette.elevatedSheet,
            surfaceVariant = palette.cardSurface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.hairline,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.background,
            surface = palette.elevatedSheet,
            surfaceVariant = palette.cardSurface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.hairline,
        )
    }

    CompositionLocalProvider(LocalCalSolvePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CalSolveTypography,
            content = content,
        )
    }
}
