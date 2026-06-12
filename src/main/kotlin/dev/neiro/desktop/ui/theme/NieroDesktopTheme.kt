package dev.neiro.desktop.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class NeiroPalette(
    val background: Color = NieroBackground,
    val surface: Color = NieroSurface,
    val accent: Color = NieroAccent,
    val textPrimary: Color = NieroTextPrimary,
    val textSecondary: Color = NieroTextSecondary
)

val LocalNeiroPalette = staticCompositionLocalOf { NeiroPalette() }

@Composable
fun NieroDesktopTheme(
    palette: NeiroPalette = NeiroPalette(),
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary          = palette.accent,
        onPrimary        = NieroTextPrimary,
        primaryContainer = palette.surface,
        secondary        = palette.accent.copy(alpha = 0.7f),
        background       = palette.background,
        surface          = palette.surface,
        surfaceVariant   = NieroSurfaceHigh,
        onBackground     = palette.textPrimary,
        onSurface        = palette.textPrimary,
        onSurfaceVariant = palette.textSecondary,
        outline          = NieroDivider,
        error            = Color(0xFFCF6679)
    )

    CompositionLocalProvider(LocalNeiroPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NieroTypography,
            content = content
        )
    }
}
