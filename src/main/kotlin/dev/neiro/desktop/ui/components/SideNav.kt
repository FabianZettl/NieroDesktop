package dev.neiro.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.PlaylistDto
import dev.neiro.desktop.ui.NavigationState
import dev.neiro.desktop.ui.Screen
import dev.neiro.desktop.ui.theme.LocalNeiroDarkMode
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroDivider
import dev.neiro.desktop.ui.theme.NeiroDividerLight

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

    val sidebarBg    = if (isDark) palette.surface.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.88f)
    val dividerColor = if (isDark) NeiroDivider else NeiroDividerLight

    var collapsed        by remember { mutableStateOf(false) }
    var libraryExpanded  by remember { mutableStateOf(true) }
    var playlists        by remember { mutableStateOf<List<PlaylistDto>>(emptyList()) }

    LaunchedEffect(client) {
        playlists = client?.getPlaylists() ?: emptyList()
    }

    val sidebarWidth by animateDpAsState(
        targetValue = if (collapsed) 56.dp else 230.dp,
        animationSpec = tween(220),
        label = "sidebarWidth"
    )

    Column(
        modifier = Modifier
            .width(sidebarWidth)
            .fillMaxHeight()
            .background(Brush.verticalGradient(listOf(sidebarBg, sidebarBg)))
    ) {
        // ── Header ────────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = if (collapsed) 4.dp else 12.dp),
            contentAlignment = if (collapsed) Alignment.Center else Alignment.CenterStart
        ) {
            if (collapsed) {
                // Collapsed: just the expand toggle
                IconButton(
                    onClick = { collapsed = false },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.MenuOpen, "Aufklappen", tint = palette.textSecondary, modifier = Modifier.size(20.dp))
                }
            } else if (canGoBack) {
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
                // Expanded: app name + collapse button
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "音色  Neiro",
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { collapsed = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Default.MenuOpen, "Einklappen",
                            tint = palette.textSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        HorizontalDivider(color = dividerColor.copy(alpha = 0.5f), thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = if (collapsed) 6.dp else 8.dp))

        // ── Search ────────────────────────────────────────────────────────
        if (collapsed) {
            // Just a search icon button
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = { onNavigate(Screen.Search) },
                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp))
                        .background(
                            if (activeTab is Screen.Search)
                                palette.accent.copy(alpha = 0.15f)
                            else Color.Transparent
                        )
                ) {
                    Icon(Icons.Default.Search, "Suchen",
                        tint = if (activeTab is Screen.Search) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(18.dp))
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.textPrimary.copy(alpha = if (isDark) 0.07f else 0.08f))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    BasicTextField(
                        value = NavigationState.searchQuery,
                        onValueChange = { q ->
                            NavigationState.searchQuery = q
                            NavigationState.navigate(Screen.Search)
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.sp),
                        visualTransformation = VisualTransformation.None,
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (NavigationState.searchQuery.isEmpty()) {
                                Text("Suchen…", color = palette.textSecondary, fontSize = 13.sp)
                            }
                            inner()
                        }
                    )
                    if (NavigationState.searchQuery.isNotEmpty()) {
                        Icon(Icons.Default.Close, null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(14.dp).clickable { NavigationState.searchQuery = "" })
                    }
                }
            }
        }

        // ── Nav items ─────────────────────────────────────────────────────
        LazyColumn(modifier = Modifier.weight(1f)) {
            if (!collapsed) {
                item {
                    Spacer(Modifier.height(10.dp))
                    CollapsibleSectionHeader(
                        label   = "Meine Bibliothek",
                        expanded = libraryExpanded,
                        color   = palette.textSecondary.copy(alpha = 0.8f),
                        onClick = { libraryExpanded = !libraryExpanded }
                    )
                }
            } else {
                item { Spacer(Modifier.height(6.dp)) }
            }

            item {
                val show = !collapsed || true // always show nav items in collapsed mode
                if (!collapsed) {
                    AnimatedVisibility(
                        visible = libraryExpanded,
                        enter   = expandVertically(),
                        exit    = shrinkVertically()
                    ) {
                        NavColumn(activeTab, collapsed, palette.accent, isDark, onNavigate)
                    }
                } else {
                    NavColumn(activeTab, collapsed, palette.accent, isDark, onNavigate)
                }
            }

            if (!collapsed) {
                // ── Playlists section ─────────────────────────────────────
                item {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Wiedergabelisten", color = palette.textSecondary.copy(alpha = 0.8f),
                            fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = { onNavigate(Screen.Playlists) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Add, "Playlists",
                                tint = palette.textSecondary.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (playlists.isEmpty()) {
                    item {
                        Text("Keine Playlists", color = palette.textSecondary.copy(alpha = 0.5f),
                            fontSize = 12.sp, modifier = Modifier.padding(start = 28.dp, top = 4.dp, bottom = 4.dp))
                    }
                } else {
                    items(playlists, key = { "pl_${it.id}" }) { playlist ->
                        PlaylistNavItem(
                            name     = playlist.name,
                            selected = false,
                            color    = palette.textSecondary,
                            accent   = palette.accent,
                            isDark   = isDark,
                            onClick  = { onNavigate(Screen.PlaylistDetail(playlist.id, playlist.name)) }
                        )
                    }
                }
            } else {
                // Collapsed: show playlists icon as shortcut
                item {
                    Spacer(Modifier.height(4.dp))
                    NavItem(Icons.Default.QueueMusic, "Playlists",
                        activeTab is Screen.Playlists, palette.accent, isDark, collapsed) { onNavigate(Screen.Playlists) }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }

        // ── Bottom: Settings ──────────────────────────────────────────────
        HorizontalDivider(color = dividerColor.copy(alpha = 0.5f), thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = if (collapsed) 6.dp else 8.dp))
        Spacer(Modifier.height(4.dp))
        NavItem(Icons.Default.Settings, "Einstellungen", activeTab is Screen.Settings,
            palette.accent, isDark, collapsed) { onNavigate(Screen.Settings) }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun NavColumn(
    activeTab: Screen,
    collapsed: Boolean,
    accent: Color,
    isDark: Boolean,
    onNavigate: (Screen) -> Unit
) {
    Column {
        NavItem(Icons.Default.Home,         "Home",        activeTab is Screen.Home,       accent, isDark, collapsed) { onNavigate(Screen.Home) }
        NavItem(Icons.Default.LibraryMusic, "Browser",     activeTab is Screen.Browser,    accent, isDark, collapsed) { onNavigate(Screen.Browser) }
        NavItem(Icons.Default.Favorite,     "Favoriten",   activeTab is Screen.Starred,    accent, isDark, collapsed) { onNavigate(Screen.Starred) }
        NavItem(Icons.Default.Album,        "Alben",       activeTab is Screen.Albums,     accent, isDark, collapsed) { onNavigate(Screen.Albums) }
        NavItem(Icons.Default.Person,       "Interpreten", activeTab is Screen.AllArtists, accent, isDark, collapsed) { onNavigate(Screen.AllArtists) }
        NavItem(Icons.Default.Category,     "Genres",      activeTab is Screen.Genres,     accent, isDark, collapsed) { onNavigate(Screen.Genres) }
        NavItem(Icons.Default.Radio,        "Radiosender", activeTab is Screen.Radio,      accent, isDark, collapsed) { onNavigate(Screen.Radio) }
        NavItem(Icons.Default.Podcasts,     "Podcasts",    activeTab is Screen.Podcasts,   accent, isDark, collapsed) { onNavigate(Screen.Podcasts) }
        NavItem(Icons.Default.Usb,          "Gerät",       activeTab is Screen.DeviceSync, accent, isDark, collapsed) { onNavigate(Screen.DeviceSync) }
    }
}

// ── Reusable components ───────────────────────────────────────────────────────

@Composable
private fun CollapsibleSectionHeader(label: String, expanded: Boolean, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(start = 18.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp, modifier = Modifier.weight(1f))
        Icon(
            if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
            contentDescription = null, tint = color, modifier = Modifier.size(14.dp)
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
    collapsed: Boolean = false,
    onClick: () -> Unit
) {
    val palette    = LocalNeiroPalette.current
    val selectedBg = if (isDark) accentColor.copy(alpha = 0.18f) else accentColor.copy(alpha = 0.12f)
    val bg         = if (selected) selectedBg else Color.Transparent
    val fg         = if (selected) accentColor else palette.textSecondary

    if (collapsed) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(18.dp))
            }
        }
    } else {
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
            Text(label, color = fg, fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        }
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(8.dp)).background(bg).clickable(onClick = onClick)
            .padding(start = 28.dp, end = 10.dp, top = 7.dp, bottom = 7.dp)
    ) {
        Icon(Icons.Default.QueueMusic, null, tint = fg.copy(alpha = 0.6f), modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(8.dp))
        Text(name, color = fg, fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}
