package dev.neiro.desktop.player

import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.LastFmClient
import dev.neiro.desktop.data.api.LfmLovedTrack
import dev.neiro.desktop.data.prefs.DesktopPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Backfills Subsonic "starred" from Last.fm "loved" tracks — one-directional (loved -> starred
 * only, never un-stars), so it's safe to re-run repeatedly. Runs automatically in the background;
 * there's no manual trigger since it's cheap and idempotent.
 */
object LastFmLovedSync {
    private const val INTERVAL_MS = 60 * 60 * 1000L // 1h

    fun start(scope: CoroutineScope) {
        scope.launch {
            while (true) {
                runCatching { syncOnce() }
                delay(INTERVAL_MS)
            }
        }
    }

    private suspend fun syncOnce() {
        val prefs = DesktopPreferences.prefs.value
        val username = prefs.lastFmUsername
        if (username.isBlank()) return
        val client = AppState.client.value ?: return

        val lfm = LastFmClient()
        val loved = lfm.getLovedTracks(username)
        lfm.close()

        for (track in loved) {
            val match = resolveLocalSong(client, track) ?: continue
            if (match.starred == null) client.star(match.id)
        }
    }

    private suspend fun resolveLocalSong(
        client: dev.neiro.desktop.data.api.SubsonicClient,
        loved: LfmLovedTrack
    ): dev.neiro.desktop.data.api.SongDto? {
        val results = client.search(loved.name).song
        val artist = loved.artist.name
        return results.firstOrNull { it.title.equals(loved.name, ignoreCase = true) && it.artist?.equals(artist, ignoreCase = true) == true }
            ?: results.firstOrNull { it.title.equals(loved.name, ignoreCase = true) }
    }
}
