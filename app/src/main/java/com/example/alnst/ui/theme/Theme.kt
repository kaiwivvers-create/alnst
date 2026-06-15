package com.example.alnst.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StageColorScheme = darkColorScheme(
    primary = GlowPink,
    secondary = GlowBlue,
    tertiary = MutedLavender,
    background = DeepBlack,
    surface = PanelSurface,
    onPrimary = DeepBlack,
    onSecondary = DeepBlack,
    onBackground = SoftWhite,
    onSurface = SoftWhite
)

@Composable
fun AlnstTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StageColorScheme,
        typography = Typography,
        content = content
    )
}
