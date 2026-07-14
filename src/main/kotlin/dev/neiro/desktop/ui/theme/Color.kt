package dev.neiro.desktop.ui.theme

import androidx.compose.ui.graphics.Color

// ── Dark mode ─────────────────────────────────────────────────────────────────
val NeiroBackground    = Color(0xFF0D0D0F)
val NeiroSurface       = Color(0xFF1C1C1E)
val NeiroSurfaceHigh   = Color(0xFF2C2C2E)
val NeiroAccent        = Color(0xFFE5484D)
val NeiroTextPrimary   = Color(0xFFFFFFFF)
val NeiroTextSecondary = Color(0xFF8E8E93)
val NeiroDivider       = Color(0xFF38383A)
val NeiroOverlay       = Color(0x80000000)

// ── Light mode ────────────────────────────────────────────────────────────────
val NeiroBackgroundLight    = Color(0xFFF2F2F7)
val NeiroSurfaceLight       = Color(0xFFFFFFFF)
val NeiroSurfaceHighLight   = Color(0xFFE5E5EA)
val NeiroTextPrimaryLight   = Color(0xFF1C1C1E)
val NeiroTextSecondaryLight = Color(0xFF6C6C70)
val NeiroDividerLight       = Color(0xFFC6C6C8)

fun defaultPalette(dark: Boolean) = NeiroPalette(
    background    = if (dark) NeiroBackground    else NeiroBackgroundLight,
    surface       = if (dark) NeiroSurface       else NeiroSurfaceLight,
    accent        = NeiroAccent,
    textPrimary   = if (dark) NeiroTextPrimary   else NeiroTextPrimaryLight,
    textSecondary = if (dark) NeiroTextSecondary else NeiroTextSecondaryLight
)
