package dev.neiro.desktop

import dev.neiro.desktop.data.api.SubsonicClient
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.player.DesktopPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Singleton app-level objects shared across all screens. */
object AppState {
    private val _client = MutableStateFlow<SubsonicClient?>(null)
    val client: StateFlow<SubsonicClient?> = _client

    val player = DesktopPlayer()

    fun initClient() {
        val p = DesktopPreferences.prefs.value
        if (p.serverUrl.isBlank() || p.username.isBlank()) return
        _client.value?.close()
        val c = SubsonicClient(p.serverUrl, p.username, p.password)
        player.setStreamUrlProvider { songId -> c.streamUrl(songId, p.streamingBitrate) }
        _client.value = c
    }
}
