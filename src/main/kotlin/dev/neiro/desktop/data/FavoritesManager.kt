package dev.neiro.desktop.data

import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.LastFmClient
import dev.neiro.desktop.data.api.SongDto
import dev.neiro.desktop.data.prefs.DesktopPreferences

/**
 * Keeps Subsonic "starred" and Last.fm "loved" in sync for tracks. Albums/artists only
 * have a Subsonic star (Last.fm has no equivalent concept for those).
 */
object FavoritesManager {
    /** Toggles the star for any item (song/album/artist) id. Returns the new starred state. */
    suspend fun toggleStar(id: String, currentlyStarred: Boolean): Boolean {
        val client = AppState.client.value ?: return currentlyStarred
        val ok = if (currentlyStarred) client.unstar(id) else client.star(id)
        return if (ok) !currentlyStarred else currentlyStarred
    }

    /** Toggles Subsonic star AND Last.fm love together for a track. Returns the new starred state. */
    suspend fun toggleTrackFavorite(song: SongDto, currentlyStarred: Boolean): Boolean {
        val client = AppState.client.value ?: return currentlyStarred
        val ok = if (currentlyStarred) client.unstar(song.id) else client.star(song.id)
        if (!ok) return currentlyStarred

        val sessionKey = DesktopPreferences.prefs.value.lastFmSessionKey
        if (sessionKey.isNotBlank()) {
            val lfm = LastFmClient()
            if (currentlyStarred) lfm.unloveTrack(song.title, song.artist ?: "", sessionKey)
            else lfm.loveTrack(song.title, song.artist ?: "", sessionKey)
            lfm.close()
        }
        return !currentlyStarred
    }
}
