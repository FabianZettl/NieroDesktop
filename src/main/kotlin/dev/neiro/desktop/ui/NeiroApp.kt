package dev.neiro.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.ui.album.AlbumScreen
import dev.neiro.desktop.ui.artist.ArtistScreen
import dev.neiro.desktop.ui.home.HomeScreen
import dev.neiro.desktop.ui.home.ManageSectionsScreen
import dev.neiro.desktop.ui.library.AlbumsScreen
import dev.neiro.desktop.ui.library.ArtistsScreen
import dev.neiro.desktop.ui.library.GenresScreen
import dev.neiro.desktop.ui.library.PlaylistDetailScreen
import dev.neiro.desktop.ui.library.PlaylistsScreen
import dev.neiro.desktop.ui.library.PodcastDetailScreen
import dev.neiro.desktop.ui.library.PodcastsScreen
import dev.neiro.desktop.ui.library.RadioScreen
import dev.neiro.desktop.ui.library.StarredScreen
import dev.neiro.desktop.ui.player.MiniPlayer
import dev.neiro.desktop.ui.player.NowPlayingScreen
import dev.neiro.desktop.ui.search.SearchScreen
import dev.neiro.desktop.ui.settings.SettingsScreen
import dev.neiro.desktop.ui.setup.SetupScreen
import dev.neiro.desktop.ui.sync.DeviceSyncScreen
import dev.neiro.desktop.ui.browser.BrowserScreen
import dev.neiro.desktop.ui.components.QueuePanel
import dev.neiro.desktop.ui.components.SideNav
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroPalette
import dev.neiro.desktop.ui.theme.NeiroDesktopTheme
import dev.neiro.desktop.ui.theme.defaultPalette
import dev.neiro.desktop.ui.theme.extractPalette

@Composable
fun NeiroApp() {
    val prefs by DesktopPreferences.prefs.collectAsState()

    LaunchedEffect(prefs.serverUrl, prefs.username) {
        if (prefs.serverUrl.isNotBlank() && prefs.username.isNotBlank()) {
            AppState.initClient()
        }
    }

    if (!DesktopPreferences.isConfigured()) {
        SetupScreen(onDone = { AppState.initClient() })
        return
    }

    val isDark = prefs.isDarkMode
    val playerState by AppState.player.state.collectAsState()
    val client by AppState.client.collectAsState()
    val viewingPalette by AppState.viewingPalette.collectAsState()

    // Palette from the currently playing song
    var playingPalette by remember { mutableStateOf(defaultPalette(isDark)) }
    LaunchedEffect(playerState.currentSong?.coverArt, isDark) {
        val url = playerState.currentSong?.coverArt?.let { client?.coverArtUrl(it) }
        playingPalette = if (url != null) extractPalette(url) else defaultPalette(isDark)
    }

    // Prefer the viewing palette (album/artist screen) over the playing palette
    val activePalette: NeiroPalette = viewingPalette ?: playingPalette

    // In light mode, keep background/surface from the light defaults but keep accent
    val finalPalette = if (isDark) activePalette else activePalette.copy(
        background    = defaultPalette(false).background,
        surface       = defaultPalette(false).surface,
        textPrimary   = defaultPalette(false).textPrimary,
        textSecondary = defaultPalette(false).textSecondary
    )

    // A fixed accent color overrides whatever was extracted from the cover art
    val themedPalette = if (prefs.accentColorMode == "static") {
        finalPalette.copy(accent = Color(prefs.customAccentColor))
    } else {
        finalPalette
    }

    NeiroDesktopTheme(palette = themedPalette, isDark = isDark) {
        val currentPalette = LocalNeiroPalette.current
        val current = NavigationState.current
        var queueVisible by remember { mutableStateOf(true) }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(currentPalette.background)
        ) {
            SideNav(
                activeTab = NavigationState.activeTab,
                canGoBack = NavigationState.canGoBack,
                onNavigate = { NavigationState.navigate(it) },
                onBack = { NavigationState.back() }
            )

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Box(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = current,
                        transitionSpec = {
                            fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                        },
                        label = "screenTransition"
                    ) { s ->
                    when (s) {
                        is Screen.Home -> HomeScreen(
                            onAlbumClick  = { NavigationState.navigate(Screen.Album(it.id, it.name)) },
                            onArtistClick = { NavigationState.navigate(Screen.Artist(it.id, it.name)) }
                        )
                        is Screen.Albums -> AlbumsScreen(
                            onAlbumClick = { NavigationState.navigate(Screen.Album(it.id, it.name)) }
                        )
                        is Screen.AllArtists -> ArtistsScreen(
                            onArtistClick = { NavigationState.navigate(Screen.Artist(it.id, it.name)) }
                        )
                        is Screen.Playlists -> PlaylistsScreen(
                            onOpenPlaylist = { NavigationState.navigate(Screen.PlaylistDetail(it.id, it.name)) }
                        )
                        is Screen.Search -> SearchScreen(
                            onAlbumClick  = { NavigationState.navigate(Screen.Album(it.id, it.name)) },
                            onArtistClick = { NavigationState.navigate(Screen.Artist(it.id, it.name)) }
                        )
                        is Screen.Settings -> SettingsScreen(onDone = { AppState.initClient() })
                        is Screen.DeviceSync -> DeviceSyncScreen()
                        is Screen.Starred -> StarredScreen()
                        is Screen.Genres -> GenresScreen(
                            onGenreClick = { NavigationState.navigate(Screen.Genre(it)) }
                        )
                        is Screen.Radio -> RadioScreen()
                        is Screen.Browser -> BrowserScreen(
                            onAlbumClick = { NavigationState.navigate(Screen.Album(it.id, it.name)) }
                        )
                        is Screen.Podcasts -> PodcastsScreen(
                            onOpen = { NavigationState.navigate(Screen.PodcastDetail(it.id)) }
                        )
                        is Screen.PodcastDetail -> PodcastDetailScreen(
                            subscriptionId = s.subscriptionId,
                            onBack = { NavigationState.back() }
                        )
                        is Screen.Genre -> AlbumsScreen(
                            genre = s.name,
                            onAlbumClick = { NavigationState.navigate(Screen.Album(it.id, it.name)) }
                        )
                        is Screen.Album -> AlbumScreen(
                            albumId = s.albumId,
                            onArtistClick = { id, name -> NavigationState.navigate(Screen.Artist(id, name)) },
                            onBack = { NavigationState.back() }
                        )
                        is Screen.Artist -> ArtistScreen(
                            artistId = s.artistId,
                            onAlbumClick = { NavigationState.navigate(Screen.Album(it.id, it.name)) },
                            onBack = { NavigationState.back() }
                        )
                        is Screen.NowPlaying -> NowPlayingScreen(onBack = { NavigationState.back() })
                        is Screen.ManageSections -> ManageSectionsScreen(onBack = { NavigationState.back() })
                        is Screen.PlaylistDetail -> PlaylistDetailScreen(
                            playlistId = s.playlistId,
                            onBack = { NavigationState.back() }
                        )
                    }
                    }
                }
                MiniPlayer()
            }

            QueuePanel(
                visible   = queueVisible,
                onToggle  = { queueVisible = !queueVisible }
            )
        }
    }
}
