package dev.neiro.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.PlaylistDto
import dev.neiro.desktop.ui.Screen
import dev.neiro.desktop.ui.theme.LocalNeiroDarkMode
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroDivider
import dev.neiro.desktop.ui.theme.NieroDividerLight
import kotlinx.coroutines.launch

@Composable
fun SideNav(
    activeTab: Screen,
    canGoBack: Boolean,
    onNavigate: (Screen) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalNeiroPalette.current
    val isDark  = LocalNeiroDarkMode.current
    val client  by AppState.client.collectAsState()
    val scope   = rememberCoroutineScope()

    val sidebarBg    = if (isDark) palette.surface.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.88f)
    val dividerColor = if (isDark) NieroDivider else NieroDividerLight

    var libraryExpanded  by remember { mutableStateOf(true) }
    var playlists        by remember { mutableStateOf<List<PlaylistDto>>(emptyList()) }

    LaunchedEffect(client) {
        playlists = client?.getPlaylists() ?: emptyList()
    }

    Column(
        modifier = Modifier
            .width(230.dp)
            .fillMaxHeight()
            .background(Brush.verticalGradient(listOf(sidebarBg, sidebarBg)))
    ) {
        // ── App header ─────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            if (canGoBack) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück",
                        tint = palette.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Zurück", color = palette.accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            } else {
                Text("音色  Neiro", color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        HorizontalDivider(color = dividerColor.copy(alpha = 0.5f), thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 8.dp))

        LazyColumn(modifier = Modifier.weight(1f)) {
            // ── Meine Bibliothek (collapsible) ────────────────────────────
            item {
                Spacer(Modifier.height(10.dp))
                CollapsibleSectionHeader(
                    label   = "Meine Bibliothek",
                    expanded = libraryExpanded,
                    color   = palette.textSecondary.copy(alpha = 0.8f),
                    onClick = { libraryExpanded = !libraryExpanded }
                )
            }
            item {
                AnimatedVisibility(
                    visible = libraryExpanded,
                    enter   = expandVertically(),
                    exit    = shrinkVertically()
                ) {
                    Column {
                        NavItem(Icons.Default.Home,        "Home",         activeTab is Screen.Home,       palette.accent, isDark) { onNavigate(Screen.Home) }
                        NavItem(Icons.Default.Favorite,    "Favoriten",    activeTab is Screen.Starred,    palette.accent, isDark) { onNavigate(Screen.Starred) }
                        NavItem(Icons.Default.Album,       "Alben",        activeTab is Screen.Albums,     palette.accent, isDark) { onNavigate(Screen.Albums) }
                        NavItem(Icons.Default.Person,      "Interpreten",  activeTab is Screen.AllArtists, palette.accent, isDark) { onNavigate(Screen.AllArtists) }
                        NavItem(Icons.Default.Category,    "Genres",       activeTab is Screen.Genres,     palette.accent, isDark) { onNavigate(Screen.Genres) }
                        NavItem(Icons.Default.Radio,       "Radiosender",  activeTab is Screen.Radio,      palette.accent, isDark) { onNavigate(Screen.Radio) }
                        NavItem(Icons.Default.Search,      "Suchen",       activeTab is Screen.Search,     palette.accent, isDark) { onNavigate(Screen.Search) }
                        NavItem(Icons.Default.Usb,         "Gerät",        activeTab is Screen.DeviceSync, palette.accent, isDark) { onNavigate(Screen.DeviceSync) }
                    }
                }
            }

            // ── Wiedergabelisten ──────────────────────────────────────────
            item {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Wiedergabelisten",
                        color = palette.textSecondary.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onNavigate(Screen.Playlists) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Playlists",
                            tint = palette.textSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (playlists.isEmpty()) {
                item {
                    Text(
                        "Keine Playlists",
                        color = palette.textSecondary.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 28.dp, top = 4.dp, bottom = 4.dp)
                    )
                }
            } else {
                items(playlists, key = { "pl_${it.id}" }) { playlist ->
                    PlaylistNavItem(
                        name     = playlist.name,
                        selected = false,
                        color    = palette.textSecondary,
                        accent   = palette.accent,
                        isDark   = isDark,
                        onClick  = {
                            scope.launch {
                                val full = client?.getPlaylist(playlist.id)
                                full?.entry?.let { AppState.player.playQueue(it) }
                            }
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }

        // ── Bottom: Settings ───────────────────────────────────────────────
        HorizontalDivider(color = dividerColor.copy(alpha = 0.5f), thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 8.dp))
        Spacer(Modifier.height(4.dp))
        NavItem(Icons.Default.Settings, "Einstellungen", activeTab is Screen.Settings, palette.accent, isDark) {
            onNavigate(Screen.Settings)
        }
        Spacer(Modifier.height(8.dp))
    }
}

// ── Reusable components ───────────────────────────────────────────────────────

@Composable
private fun CollapsibleSectionHeader(label: String, expanded: Boolean, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 18.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            modifier = Modifier.weight(1f)
        )
        Icon(
            if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp)
        )
    }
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
    val palette    = LocalNeiroPalette.current
    val selectedBg = if (isDark) accentColor.copy(alpha = 0.18f) else accentColor.copy(alpha = 0.12f)
    val bg         = if (selected) selectedBg else Color.Transparent
    val fg         = if (selected) accentColor else palette.textSecondary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = fg, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun PlaylistNavItem(
    name: String,
    selected: Boolean,
    color: Color,
    accent: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val selectedBg = if (isDark) accent.copy(alpha = 0.18f) else accent.copy(alpha = 0.12f)
    val bg         = if (selected) selectedBg else Color.Transparent
    val fg         = if (selected) accent else color

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(start = 28.dp, end = 10.dp, top = 7.dp, bottom = 7.dp)
    ) {
        Icon(Icons.Default.QueueMusic, null, tint = fg.copy(alpha = 0.6f), modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            name,
            color = fg,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}
