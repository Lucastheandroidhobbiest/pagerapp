package com.lucastestlab.pagerapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PagerPalette {
    val Background = Color(0xFF0F172A)
    val Surface = Color(0xFF1E293B)
    val Primary = Color(0xFF38BDF8)
    val OnPrimary = Color(0xFF0F172A)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
}

@Composable
fun PagerTheme(content: @Composable () -> Unit) {
    val darkColorScheme = darkColorScheme(
        primary = PagerPalette.Primary,
        background = PagerPalette.Background,
        surface = PagerPalette.Surface,
        onPrimary = PagerPalette.OnPrimary,
        onBackground = PagerPalette.TextPrimary,
        onSurface = PagerPalette.TextPrimary
    )
    MaterialTheme(
        colorScheme = darkColorScheme,
        content = content
    )
}
