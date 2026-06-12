package dev.neiro.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neiro.desktop.ui.NavDest
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroDivider
import dev.neiro.desktop.ui.theme.NieroSurface

@Composable
fun SideNav(current: NavDest, onNavigate: (NavDest) -> Unit) {
    val palette = LocalNeiroPalette.current

    Column(
        modifier = Modifier
            .width(220.dp)
            .fillMaxHeight()
            .background(NieroSurface)
            .padding(vertical = 16.dp)
    ) {
        // App title
        Text(
            text = "Neiro",
            color = palette.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = NieroDivider, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(8.dp))

        NavItem(Icons.Default.Home,     "Home",     current == NavDest.Home,     palette.accent) { onNavigate(NavDest.Home) }
        NavItem(Icons.Default.LibraryMusic, "Library", current == NavDest.Library, palette.accent) { onNavigate(NavDest.Library) }
        NavItem(Icons.Default.Search,   "Search",   current == NavDest.Search,   palette.accent) { onNavigate(NavDest.Search) }

        Spacer(Modifier.weight(1f))

        HorizontalDivider(color = NieroDivider, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(8.dp))
        NavItem(Icons.Default.Settings, "Settings", current == NavDest.Settings, palette.accent) { onNavigate(NavDest.Settings) }
    }
}

@Composable
private fun NavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    val palette = LocalNeiroPalette.current
    val bg = if (selected) accentColor.copy(alpha = 0.15f) else androidx.compose.ui.graphics.Color.Transparent
    val fg = if (selected) accentColor else palette.textSecondary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = fg,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
