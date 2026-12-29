package com.wearfit.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val VoltLime = Color(0xFFC8FF00)
val ObsidianBg = Color(0xFF080A0D)
val ObsidianSurface = Color(0xFF11151C)
val ObsidianElevated = Color(0xFF1A202B)
val ObsidianOutline = Color(0xFF262F3F)
val PrGold = Color(0xFFFACC15)

private val WearFitColorScheme = darkColorScheme(
    primary = VoltLime,
    onPrimary = Color(0xFF080A0D),
    primaryContainer = Color(0xFF263300),
    onPrimaryContainer = Color(0xFFE6FF8A),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF042030),
    secondaryContainer = Color(0xFF0E344B),
    onSecondaryContainer = Color(0xFFD6F1FF),
    background = ObsidianBg,
    onBackground = Color(0xFFF5F7FA),
    surface = ObsidianSurface,
    onSurface = Color(0xFFF5F7FA),
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = Color(0xFF8C97A8),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF1D2430),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3B0909)
)

private val WearFitTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun WearFitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WearFitColorScheme,
        typography = WearFitTypography,
        content = content
    )
}
