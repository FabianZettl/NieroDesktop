package dev.neiro.desktop.ui

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.ui.home.HomeScreen
import dev.neiro.desktop.ui.library.LibraryScreen
import dev.neiro.desktop.ui.player.MiniPlayer
import dev.neiro.desktop.ui.search.SearchScreen
import dev.neiro.desktop.ui.settings.SettingsScreen
import dev.neiro.desktop.ui.setup.SetupScreen
import dev.neiro.desktop.ui.components.SideNav
import dev.neiro.desktop.ui.theme.LocalNeiroPalette

enum class NavDest { Home, Library, Search, Settings }

@Composable
fun NieroApp() {
    val prefs by DesktopPreferences.prefs.collectAsState()
    val palette = LocalNeiroPalette.current

    LaunchedEffect(prefs.serverUrl, prefs.username) {
        if (prefs.serverUrl.isNotBlank() && prefs.username.isNotBlank()) {
            AppState.initClient()
        }
    }

    if (!DesktopPreferences.isConfigured()) {
        SetupScreen(onDone = { AppState.initClient() })
        return
    }

    var currentDest by remember { mutableStateOf(NavDest.Home) }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        SideNav(
            current = currentDest,
            onNavigate = { currentDest = it }
        )

        Column(modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.weight(1f)) {
                when (currentDest) {
                    NavDest.Home     -> HomeScreen()
                    NavDest.Library  -> LibraryScreen()
                    NavDest.Search   -> SearchScreen()
                    NavDest.Settings -> SettingsScreen(onDone = { AppState.initClient() })
                }
            }
            MiniPlayer()
        }
    }
}
