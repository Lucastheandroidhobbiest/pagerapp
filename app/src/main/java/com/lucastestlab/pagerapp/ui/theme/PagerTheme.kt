package com.lucastestlab.pagerapp.ui.theme

import androidx.compose.material.MaterialTheme
import androidx.compose.material.darkColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PagerPalette {
    val Background = Color(0xFF0B1220)
    val Surface = Color(0xFF141E30)
    val SurfaceElevated = Color(0xFF1E293B)
    val Border = Color(0xFF334155)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val AccentAmber = Color(0xFFF59E0B)
    val AccentCyan = Color(0xFF38BDF8)
    val OnlineGreen = Color(0xFF22C55E)
    val UrgentRed = Color(0xFFEF4444)
    val InProgressBlue = Color(0xFF3B82F6)
    val DeclinedOrange = Color(0xFFF97316)
}

private val PagerDarkColors = darkColors(
    primary = PagerPalette.AccentAmber,
    primaryVariant = Color(0xFFD97706),
    secondary = PagerPalette.AccentCyan,
    secondaryVariant = Color(0xFF0284C7),
    background = PagerPalette.Background,
    surface = PagerPalette.Surface,
    error = PagerPalette.UrgentRed,
    onPrimary = Color(0xFF0F172A),
    onSecondary = Color(0xFF0F172A),
    onBackground = PagerPalette.TextPrimary,
    onSurface = PagerPalette.TextPrimary,
    onError = Color.White
)

@Composable
fun PagerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = PagerDarkColors,
        content = content
    )
}
