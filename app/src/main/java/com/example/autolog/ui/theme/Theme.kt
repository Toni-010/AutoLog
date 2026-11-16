
package com.example.autolog.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable

private val AutoLogDarkColors = darkColorScheme(
    primary = AutoOrange,
    onPrimary = DarkBackground,

    secondary = AutoYellow,
    onSecondary = DarkBackground,

    background = DarkBackground,
    onBackground = TextPrimary,

    surface = DarkSurface,
    onSurface = TextPrimary,

    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondary,

    outline = BorderColor,

    error = ErrorColor,
    onError = DarkBackground
)

@Composable
fun AutoLogTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AutoLogDarkColors,
        typography = Typography(),
        content = content
    )
}
