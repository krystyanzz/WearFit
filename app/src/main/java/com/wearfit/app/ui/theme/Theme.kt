package com.wearfit.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val GraphiteBg = Color(0xFF0B0D10)
val GraphiteSurface = Color(0xFF13161C)
val GraphiteElevated = Color(0xFF1B2029)
val GraphiteOutline = Color(0xFF252B36)
val IvoryPrimary = Color(0xFFF4F6F8)
val SportCoral = Color(0xFFE86A33)
val SportCoralContainer = Color(0xFF331B11)
val MutedSlate = Color(0xFF8B95A5)
val SecondarySteel = Color(0xFF7EA8BE)

private val WearFitColorScheme = darkColorScheme(
    primary = IvoryPrimary,
    onPrimary = GraphiteBg,
    primaryContainer = GraphiteElevated,
    onPrimaryContainer = IvoryPrimary,
    secondary = SportCoral,
    onSecondary = Color(0xFF1A0902),
    secondaryContainer = SportCoralContainer,
    onSecondaryContainer = Color(0xFFFFD8C4),
    tertiary = SecondarySteel,
    onTertiary = GraphiteBg,
    background = GraphiteBg,
    onBackground = IvoryPrimary,
    surface = GraphiteSurface,
    onSurface = IvoryPrimary,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = MutedSlate,
    outline = GraphiteOutline,
    outlineVariant = Color(0xFF1C212B),
    error = Color(0xFFE55353),
    onError = Color(0xFF2B0707)
)

private val WearFitTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp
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
        letterSpacing = 0.15.sp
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
