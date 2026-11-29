package com.votaseguro.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Blue = Color(0xFF1F4E8C)
private val LightBlue = Color(0xFFA9C7F0)

private val LightColors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8F0FB),
    onPrimaryContainer = Blue,
    background = Color(0xFFF4F6F9),
    surface = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = LightBlue,
    onPrimary = Color(0xFF0B2547),
    primaryContainer = Color(0xFF1B3A63),
    onPrimaryContainer = Color(0xFFD6E4F8),
)

/**
 * Same blue as the web and desktop apps; follows the phone's light or dark mode.
 */
@Composable
fun VotaSeguroTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
