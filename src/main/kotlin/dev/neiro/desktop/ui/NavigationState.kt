package dev.neiro.desktop.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

sealed class Screen {
    // Top-level sidebar tabs
    data object Home       : Screen()
    data object Albums     : Screen()
    data object AllArtists : Screen()
    data object Playlists  : Screen()
    data object Search     : Screen()
    data object Settings   : Screen()
    data object DeviceSync : Screen()
    data object Starred    : Screen()
    data object Genres     : Screen()
    data object Radio      : Screen()
    data object Browser    : Screen()
    data object Podcasts   : Screen()
    // Detail screens (pushed onto stack)
    data class Album(val albumId: String, val albumName: String = "") : Screen()
    data class Artist(val artistId: String, val artistName: String = "") : Screen()
    data class Genre(val name: String) : Screen()
    data class PlaylistDetail(val playlistId: String, val playlistName: String = "") : Screen()
    data class PodcastDetail(val subscriptionId: String) : Screen()
    data object NowPlaying : Screen()
    data object ManageSections : Screen()
}

object NavigationState {
    private val stack = mutableStateListOf<Screen>(Screen.Home)

    var searchQuery by mutableStateOf("")

    val current: Screen get() = stack.lastOrNull() ?: Screen.Home
    val canGoBack: Boolean get() = stack.size > 1

    fun navigate(screen: Screen) {
        when (screen) {
            is Screen.Home, is Screen.Albums, is Screen.AllArtists,
            is Screen.Playlists, is Screen.Search, is Screen.Settings,
            is Screen.DeviceSync, is Screen.Starred, is Screen.Genres,
            is Screen.Radio, is Screen.Browser, is Screen.Podcasts -> {
                stack.clear()
                stack.add(screen)
            }
            is Screen.NowPlaying -> {
                if (stack.lastOrNull() !is Screen.NowPlaying) stack.add(screen)
            }
            else -> stack.add(screen)
        }
    }

    fun back() {
        if (stack.size > 1) stack.removeLast()
    }

    val activeTab: Screen get() = stack.firstOrNull() ?: Screen.Home
}
