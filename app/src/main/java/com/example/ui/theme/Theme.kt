package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CypherDarkColorScheme = darkColorScheme(
    primary = KryptonGreen,
    secondary = LaserCyan,
    tertiary = TerminalAmber,
    background = SpaceDark,
    surface = SlateDeep,
    onPrimary = SpaceDark,
    onSecondary = SpaceDark,
    onTertiary = SpaceDark,
    onBackground = TextWhite,
    onSurface = TextWhite,
    error = ErrorRed
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CypherDarkColorScheme,
        typography = Typography,
        content = content
    )
}
