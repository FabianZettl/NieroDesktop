package dev.neiro.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neiro.desktop.ui.Screen
import dev.neiro.desktop.ui.theme.LocalNeiroDarkMode
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroDivider
import dev.neiro.desktop.ui.theme.NieroDividerLight

@Composable
fun SideNav(
    activeTab: Screen,
    canGoBack: Boolean,
    onNavigate: (Screen) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalNeiroPalette.current
    val isDark  = LocalNeiroDarkMode.current

    val sidebarBg = if (isDark)
        palette.surface.copy(alpha = 0.82f)
    else
        Color.White.copy(alpha = 0.88f)

    val dividerColor = if (isDark) NieroDivider else NieroDividerLight
    val sectionLabelColor = palette.textSecondary.copy(alpha = 0.7f)

    Column(
        modifier = Modifier
            .width(210.dp)
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(listOf(sidebarBg, sidebarBg))
            )
    ) {
        // ── App header ─────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            if (canGoBack) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack, "Back",
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Back", color = palette.accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            } else {
                Text(
                    "音色  Neiro",
                    color = palette.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp
                )
            }
        }

        HorizontalDivider(color = dividerColor.copy(alpha = 0.5f), thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 8.dp))

        Spacer(Modifier.height(8.dp))

        // ── Section: Library ──────────────────────────────────────────────
        SectionHeader("LIBRARY", sectionLabelColor)
        NavItem(Icons.Default.LibraryMusic, "Albums",   activeTab is Screen.Albums,     palette.accent, isDark) { onNavigate(Screen.Albums) }
        NavItem(Icons.Default.Person,       "Artists",  activeTab is Screen.AllArtists, palette.accent, isDark) { onNavigate(Screen.AllArtists) }
        NavItem(Icons.Default.QueueMusic,   "Playlists",activeTab is Screen.Playlists,  palette.accent, isDark) { onNavigate(Screen.Playlists) }

        Spacer(Modifier.height(12.dp))

        // ── Section: Browse ───────────────────────────────────────────────
        SectionHeader("BROWSE", sectionLabelColor)
        NavItem(Icons.Default.Home,   "Home",   activeTab is Screen.Home,   palette.accent, isDark) { onNavigate(Screen.Home) }
        NavItem(Icons.Default.Search, "Search", activeTab is Screen.Search, palette.accent, isDark) { onNavigate(Screen.Search) }

        Spacer(Modifier.height(12.dp))

        // ── Section: Device ───────────────────────────────────────────────
        SectionHeader("DEVICE", sectionLabelColor)
        NavItem(Icons.Default.Usb, "Device Sync", activeTab is Screen.DeviceSync, palette.accent, isDark) { onNavigate(Screen.DeviceSync) }

        Spacer(Modifier.weight(1f))

        HorizontalDivider(color = dividerColor.copy(alpha = 0.5f), thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 8.dp))
        Spacer(Modifier.height(4.dp))
        NavItem(Icons.Default.Settings, "Settings", activeTab is Screen.Settings, palette.accent, isDark) { onNavigate(Screen.Settings) }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SectionHeader(label: String, color: Color) {
    Text(
        text = label,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 18.dp, top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun NavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accentColor: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalNeiroPalette.current
    val selectedBg = if (isDark)
        accentColor.copy(alpha = 0.18f)
    else
        accentColor.copy(alpha = 0.12f)
    val bg = if (selected) selectedBg else Color.Transparent
    val fg = if (selected) accentColor else palette.textSecondary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
