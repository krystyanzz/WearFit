package com.wearfit.watch

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

private val Graphite = Color(0xFF0B0D10)
private val Surface = Color(0xFF13161C)
private val Ivory = Color(0xFFF4F6F8)
private val SportCoral = Color(0xFFE86A33)

private val colors = ColorScheme(
    background = Graphite, onBackground = Ivory,
    primary = SportCoral, onPrimary = Graphite,
    surfaceContainer = Surface, surfaceContainerLow = Surface,
    surfaceContainerHigh = Surface, onSurface = Ivory,
    onSurfaceVariant = Ivory, primaryContainer = SportCoral, onPrimaryContainer = Graphite
)

@Composable
fun WearTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
