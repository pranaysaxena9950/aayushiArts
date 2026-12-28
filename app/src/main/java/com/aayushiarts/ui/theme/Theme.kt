package com.aayushiarts.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/** The design has light colours only, so the app looks the same when the phone is in dark mode. */
private val Colors = lightColorScheme(
    primary = Ink,
    onPrimary = Surface,
    background = Paper,
    onBackground = TextDark,
    surface = Surface,
    onSurface = TextDark,
    surfaceVariant = Mist,
    onSurfaceVariant = Muted,
    outline = Line,
    error = ErrorRed,
)

@Composable
fun AayushiArtsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Typography, content = content)
}
