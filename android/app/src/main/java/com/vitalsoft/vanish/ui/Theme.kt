package com.vitalsoft.vanish.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Same tokens as qml/lib/Style.qml. Dodger blue is the main colour. */
object Palette {
    val Primary = Color(0xFF1E90FF)
    val PrimaryDeep = Color(0xFF1570CC)
    val Danger = Color(0xFFE5484D)
}

class VanishColors(
    val dark: Boolean,
    val bg: Color, val surface: Color, val text: Color, val subtext: Color, val divider: Color,
    val bubbleOther: Color, val chip: Color, val link: Color, val mention: Color
)

private val LightColors = VanishColors(
    false, Color(0xFFF3F7FC), Color(0xFFFFFFFF), Color(0xFF18212B), Color(0xFF5B6879), Color(0xFFE0E7F0),
    Color(0xFFFFFFFF), Color(0xFFE3F1FF), Color(0xFF0A62C9), Color(0xFF0A5BBE)
)
private val DarkColors = VanishColors(
    true, Color(0xFF111418), Color(0xFF1B2027), Color(0xFFECF0F5), Color(0xFF98A3B1), Color(0xFF29313B),
    Color(0xFF252C35), Color(0xFF223244), Color(0xFF7CC0FF), Color(0xFF9AD0FF)
)

val LocalVanish = staticCompositionLocalOf { LightColors }

/** theme: "system" | "light" | "dark". */
@Composable
fun VanishTheme(theme: String, content: @Composable () -> Unit) {
    val dark = when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val v = if (dark) DarkColors else LightColors
    val scheme = if (dark) darkColorScheme(
        primary = Palette.Primary, onPrimary = Color.White, background = v.bg, onBackground = v.text,
        surface = v.surface, onSurface = v.text, onSurfaceVariant = v.subtext, outlineVariant = v.divider,
        error = Palette.Danger, primaryContainer = v.chip, onPrimaryContainer = v.text,
        surfaceVariant = v.chip
    ) else lightColorScheme(
        primary = Palette.Primary, onPrimary = Color.White, background = v.bg, onBackground = v.text,
        surface = v.surface, onSurface = v.text, onSurfaceVariant = v.subtext, outlineVariant = v.divider,
        error = Palette.Danger, primaryContainer = v.chip, onPrimaryContainer = v.text,
        surfaceVariant = v.chip
    )
    CompositionLocalProvider(LocalVanish provides v) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
