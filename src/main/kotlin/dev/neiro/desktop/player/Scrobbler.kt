package dev.neiro.desktop.player

import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.prefs.DesktopPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Watches PlayerState and scrobbles to Last.fm:
 * - Sends "Now Playing" when a new track starts
 * - Scrobbles when the track has been played ≥ 30 s AND ≥ 50 % of its length (or 4 min)
 */
object Scrobbler {
    private var job: Job? = null

    fun start(scope: CoroutineScope) {
        job?.cancel()
        job = scope.launch {
            var lastSongId: String? = null
            var songStartEpoch = 0L   // unix seconds when current song started
            var scrobbled = false

            combine(AppState.player.state, AppState.player.positionMs) { state, positionMs -> state to positionMs }
                .collect { (state, positionMs) ->
                    val prefs = DesktopPreferences.prefs.value
                    val sk = prefs.lastFmSessionKey
                    val song = state.currentSong ?: return@collect

                    // ── New song detected ──────────────────────────────────
                    if (song.id != lastSongId) {
                        lastSongId = song.id
                        songStartEpoch = System.currentTimeMillis() / 1000
                        scrobbled = false

                        if (sk.isNotBlank()) {
                            launch {
                                AppState.lastFm.updateNowPlaying(
                                    trackName   = song.title,
                                    artistName  = song.artist ?: "",
                                    albumName   = song.album,
                                    durationSecs = if (song.duration > 0) song.duration else null,
                                    sessionKey  = sk
                                )
                            }
                        }
                    }

                    // ── Scrobble threshold check ───────────────────────────
                    if (!scrobbled && sk.isNotBlank() && state.isPlaying
                        && state.durationMs > 0 && positionMs >= 30_000
                    ) {
                        val halfDuration = state.durationMs / 2
                        val fourMinMs    = 4L * 60_000L
                        val threshold    = minOf(halfDuration, fourMinMs)

                        if (positionMs >= threshold) {
                            scrobbled = true
                            launch {
                                AppState.lastFm.scrobble(
                                    trackName    = song.title,
                                    artistName   = song.artist ?: "",
                                    albumName    = song.album,
                                    timestamp    = songStartEpoch,
                                    durationSecs = if (song.duration > 0) song.duration else null,
                                    sessionKey   = sk
                                )
                            }
                        }
                    }
                }
        }
    }

    fun stop() { job?.cancel() }
}
