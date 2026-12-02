package com.roman.arbiwatch

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Палитра: цвет несёт смысл. Зелёный: прибыль, жёлтый: на грани, красный: убыток или комиссии. */
object Pal {
    val night = Color(0xFF0A1220)
    val slate = Color(0xFF121C2E)
    val slate2 = Color(0xFF182438)
    val line = Color(0xFF22314A)
    val ice = Color(0xFF7CC4FF)
    val good = Color(0xFF3DDC97)
    val warn = Color(0xFFFFC857)
    val bad = Color(0xFFFF6B6B)
    val text = Color(0xFFE9EEF7)
    val muted = Color(0xFF8FA0B8)
    val onIce = Color(0xFF06121F)
}

@Composable
fun ArbiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Pal.ice,
            onPrimary = Pal.onIce,
            background = Pal.night,
            onBackground = Pal.text,
            surface = Pal.slate,
            onSurface = Pal.text,
            surfaceVariant = Pal.slate2,
            onSurfaceVariant = Pal.muted,
            outline = Pal.line
        ),
        typography = Typography(),
        content = content
    )
}
