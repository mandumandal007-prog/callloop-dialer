package com.instinct.callloop.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.instinct.callloop.model.ThemeMode

val AccentBlue = Color(0xFF38BDF8)
val AccentGreen = Color(0xFF22C55E)
val DangerRed = Color(0xFFEF4444)

val DarkBgTop = Color(0xFF0A0F1C)
val DarkBgMid = Color(0xFF11192E)
val DarkBgBottom = Color(0xFF0B101D)
val DarkCard = Color(0xFF162038)
val DarkCardBorder = Color(0xFF263554)

val LightBgTop = Color(0xFFF4F7FB)
val LightBgBottom = Color(0xFFE9EFF8)
val LightCard = Color(0xFFFFFFFF)

private val DarkColors = darkColorScheme(
    primary = AccentBlue,
    onPrimary = Color(0xFF06131F),
    secondary = AccentGreen,
    error = DangerRed,
    background = DarkBgTop,
    surface = DarkCard,
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = DarkCardBorder
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    secondary = Color(0xFF16A34A),
    error = Color(0xFFDC2626),
    background = LightBgTop,
    surface = LightCard,
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1)
)

@Composable
fun CallLoopTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    MaterialTheme(
        colorScheme = if (useDark) DarkColors else LightColors,
        content = content
    )
}
