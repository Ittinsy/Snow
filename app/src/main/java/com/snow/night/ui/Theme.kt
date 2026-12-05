package com.snow.night.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object Ec {
    val Primary = Color(0xFF409EFF)
    val Success = Color(0xFF67C23A)
    val Warning = Color(0xFFE6A23C)
    val Danger = Color(0xFFF56C6C)
    val Text = Color(0xFF303133)
    val Muted = Color(0xFF909399)
    val Border = Color(0xFFDCDFE6)
    val BorderLight = Color(0xFFEBEEF5)
    val WarningBg = Color(0xFFFDF6EC)
}

private val Scheme = lightColorScheme(
    primary = Ec.Primary,
    onPrimary = Color.White,
    background = Color.White,
    onBackground = Ec.Text,
    surface = Color.White,
    onSurface = Ec.Text,
    onSurfaceVariant = Ec.Muted,
    outline = Ec.Border,
    outlineVariant = Ec.BorderLight,
    error = Ec.Danger,
    surfaceTint = Color.Transparent,
)

private val FlatShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(6.dp),
)

@Composable
fun ContainersTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, shapes = FlatShapes, content = content)
}
