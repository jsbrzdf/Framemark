package com.example.framemark.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = Signal,
    onPrimary = Mist,
    secondary = Mist,
    onSecondary = Ink,
    secondaryContainer = PanelRaised,
    onSecondaryContainer = Mist,
    background = Ink,
    onBackground = Mist,
    surface = Panel,
    onSurface = Mist,
    onSurfaceVariant = MistDim,
    outline = Line,
)

@Composable
fun FramemarkTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content,
    )
}
