package com.namazalarm.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Emerald = Color(0xFF10B981)
val EmeraldDark = Color(0xFF047857)
val EmeraldLight = Color(0xFF6EE7B7)
val Gold = Color(0xFFD4AF37)
val GoldLight = Color(0xFFF5D67B)
val DeepNight = Color(0xFF0B1220)
val CardDark = Color(0xFF16202E)
val CardLight = Color(0xFFFFFFFF)

private val DarkScheme = darkColorScheme(
    primary = Emerald,
    onPrimary = Color.White,
    secondary = Gold,
    onSecondary = Color(0xFF1A1A1A),
    tertiary = EmeraldLight,
    background = DeepNight,
    surface = CardDark,
    onBackground = Color(0xFFE8ECF1),
    onSurface = Color(0xFFE8ECF1),
    surfaceVariant = Color(0xFF1E2A3A),
    outline = Color(0xFF3A4A5E)
)

private val LightScheme = lightColorScheme(
    primary = EmeraldDark,
    onPrimary = Color.White,
    secondary = Color(0xFF8C6D1F),
    tertiary = EmeraldDark,
    background = Color(0xFFF6F8F7),
    surface = CardLight,
    onBackground = Color(0xFF101820),
    onSurface = Color(0xFF101820),
    surfaceVariant = Color(0xFFE8F0EC)
)

@Composable
fun NamazAlarmTheme(theme: String = "DARK", darkTheme: Boolean = true, content: @Composable () -> Unit) {
    val useDark = when (theme) {
        "LIGHT" -> false
        "SYSTEM" -> darkTheme
        else -> true
    }
    MaterialTheme(
        colorScheme = if (useDark) DarkScheme else LightScheme,
        content = content
    )
}
