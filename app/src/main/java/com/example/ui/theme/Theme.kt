package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    secondary = BorderCyan,
    tertiary = NeonPink,
    background = SpaceBlack,
    surface = CyberGrey,
    onBackground = WhitePure,
    onSurface = MutedText,
    error = NeonPink
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // We force cyber dark mode for NATACHA
    dynamicColor: Boolean = false, // Disable dynamic colors to preserve Natacha's custom theme identity
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
