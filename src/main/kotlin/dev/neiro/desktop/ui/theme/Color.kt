package dev.neiro.desktop.ui.theme

import androidx.compose.ui.graphics.Color

// ── Dark mode ─────────────────────────────────────────────────────────────────
val NieroBackground    = Color(0xFF0D0D0F)
val NieroSurface       = Color(0xFF1C1C1E)
val NieroSurfaceHigh   = Color(0xFF2C2C2E)
val NieroAccent        = Color(0xFFE5484D)
val NieroTextPrimary   = Color(0xFFFFFFFF)
val NieroTextSecondary = Color(0xFF8E8E93)
val NieroDivider       = Color(0xFF38383A)
val NieroOverlay       = Color(0x80000000)

// ── Light mode ────────────────────────────────────────────────────────────────
val NieroBackgroundLight    = Color(0xFFF2F2F7)
val NieroSurfaceLight       = Color(0xFFFFFFFF)
val NieroSurfaceHighLight   = Color(0xFFE5E5EA)
val NieroTextPrimaryLight   = Color(0xFF1C1C1E)
val NieroTextSecondaryLight = Color(0xFF6C6C70)
val NieroDividerLight       = Color(0xFFC6C6C8)

fun defaultPalette(dark: Boolean) = NeiroPalette(
    background    = if (dark) NieroBackground    else NieroBackgroundLight,
    surface       = if (dark) NieroSurface       else NieroSurfaceLight,
    accent        = NieroAccent,
    textPrimary   = if (dark) NieroTextPrimary   else NieroTextPrimaryLight,
    textSecondary = if (dark) NieroTextSecondary else NieroTextSecondaryLight
)
