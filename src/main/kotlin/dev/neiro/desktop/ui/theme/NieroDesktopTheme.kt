package dev.neiro.desktop.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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
val LocalNeiroDarkMode = staticCompositionLocalOf { true }

@Composable
fun NieroDesktopTheme(
    palette: NeiroPalette = NeiroPalette(),
    isDark: Boolean = true,
    content: @Composable () -> Unit
) {
    // Animate all palette slots
    val bg   by animateColorAsState(palette.background,    tween(500), label = "bg")
    val surf by animateColorAsState(palette.surface,       tween(500), label = "surf")
    val acc  by animateColorAsState(palette.accent,        tween(500), label = "acc")
    val tp   by animateColorAsState(palette.textPrimary,   tween(500), label = "tp")
    val ts   by animateColorAsState(palette.textSecondary, tween(500), label = "ts")
    val animated = NeiroPalette(bg, surf, acc, tp, ts)

    // Keep divider consistent with mode
    val divider = if (isDark) NieroDivider else NieroDividerLight
    val surfHigh = if (isDark) NieroSurfaceHigh else NieroSurfaceHighLight

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary          = animated.accent,
            onPrimary        = Color.White,
            primaryContainer = animated.surface,
            secondary        = animated.accent.copy(alpha = 0.7f),
            background       = animated.background,
            surface          = animated.surface,
            surfaceVariant   = surfHigh,
            onBackground     = animated.textPrimary,
            onSurface        = animated.textPrimary,
            onSurfaceVariant = animated.textSecondary,
            outline          = divider,
            error            = Color(0xFFCF6679)
        )
    } else {
        lightColorScheme(
            primary          = animated.accent,
            onPrimary        = Color.White,
            primaryContainer = animated.accent.copy(alpha = 0.12f),
            secondary        = animated.accent.copy(alpha = 0.7f),
            background       = animated.background,
            surface          = animated.surface,
            surfaceVariant   = surfHigh,
            onBackground     = animated.textPrimary,
            onSurface        = animated.textPrimary,
            onSurfaceVariant = animated.textSecondary,
            outline          = divider,
            error            = Color(0xFFB00020)
        )
    }

    CompositionLocalProvider(
        LocalNeiroPalette provides animated,
        LocalNeiroDarkMode provides isDark
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NieroTypography,
            content = content
        )
    }
}
