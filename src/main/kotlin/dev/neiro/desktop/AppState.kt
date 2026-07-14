package dev.neiro.desktop

import dev.neiro.desktop.connect.NeiroConnectServer
import dev.neiro.desktop.data.api.LastFmClient
import dev.neiro.desktop.data.api.SubsonicClient
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.player.DesktopPlayer
import dev.neiro.desktop.ui.theme.NeiroPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Singleton app-level objects shared across all screens. */
object AppState {
    private val _client = MutableStateFlow<SubsonicClient?>(null)
    val client: StateFlow<SubsonicClient?> = _client

    /** Shared for the whole app lifetime — avoids spinning up a fresh HttpClient/CIO engine per call. */
    val lastFm = LastFmClient()

    val player = DesktopPlayer()

    /**
     * Palette pushed by detail screens (Album/Artist).
     * Null means "use the playing-song palette".
     */
    val viewingPalette = MutableStateFlow<NeiroPalette?>(null)

    /** Call once from Main with the app-level scope. */
    fun initConnect(scope: CoroutineScope) {
        DesktopPreferences.ensureConnectToken()
        NeiroConnectServer.start(scope)
    }

    fun restartConnect(scope: CoroutineScope) = NeiroConnectServer.restart(scope)

    fun initClient() {
        val p = DesktopPreferences.prefs.value
        if (p.serverUrl.isBlank() || p.username.isBlank()) return
        _client.value?.close()
        val c = SubsonicClient(p.serverUrl, p.username, p.password)
        player.setStreamUrlProvider { songId -> c.streamUrl(songId, p.streamingBitrate) }
        _client.value = c
    }
}
