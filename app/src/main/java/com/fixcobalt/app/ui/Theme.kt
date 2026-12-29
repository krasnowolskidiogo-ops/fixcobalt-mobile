package com.fixcobalt.app.ui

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

// Paleta Cobalt do app de PC (FixCobalt).
val CobaltBg = Color(0xFF09090B)
val CobaltBgElevated = Color(0xFF111116)
val CobaltCard = Color(0xFF17171F)
val CobaltCardHigh = Color(0xFF1D1D27)
val CobaltBorder = Color(0xFF252533)
val CobaltText = Color(0xFFF4F4F6)
val CobaltMuted = Color(0xFF9898A8)
val CobaltBlue = Color(0xFF3B82F6)
val CobaltBlueSoft = Color(0xFF1E3A8A)
val CobaltGreen = Color(0xFF22C55E)
val CobaltGreenSoft = Color(0xFF14532D)
val CobaltAmber = Color(0xFFF59E0B)
val CobaltAmberSoft = Color(0xFF78350F)
val CobaltRed = Color(0xFFEF4444)
val CobaltRedSoft = Color(0xFF450A0A)

private val FixCobaltColorScheme = darkColorScheme(
    primary = CobaltBlue,
    onPrimary = Color.White,
    primaryContainer = CobaltBlueSoft,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = CobaltGreen,
    onSecondary = Color(0xFF052E16),
    secondaryContainer = CobaltGreenSoft,
    onSecondaryContainer = Color(0xFFDCFCE7),
    tertiary = CobaltAmber,
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = CobaltAmberSoft,
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = CobaltBg,
    onBackground = CobaltText,
    surface = CobaltBg,
    onSurface = CobaltText,
    surfaceVariant = CobaltCardHigh,
    onSurfaceVariant = CobaltMuted,
    surfaceContainer = CobaltBgElevated,
    surfaceContainerHigh = CobaltCard,
    surfaceContainerHighest = CobaltCardHigh,
    outline = Color(0xFF3A3A4A),
    outlineVariant = CobaltBorder,
    error = CobaltRed,
    onError = Color.White,
    errorContainer = CobaltRedSoft,
    onErrorContainer = Color(0xFFFECACA),
    scrim = Color.Black,
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
    ),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FixCobaltTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FixCobaltColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
