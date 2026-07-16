package dev.neiro.desktop.player

import dev.neiro.desktop.AppState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Foundation for audiobook/long-podcast support: auto-bookmarks long-form tracks via the
 * OpenSubsonic bookmarks API and resumes from the saved position when one is reopened.
 * Subsonic has no dedicated "audiobook" media type to key off, so duration is the practical
 * signal — anything over 20 minutes is treated as long-form, matching how most audiobook
 * chapters and long podcast episodes are structured versus a typical 3-5 minute song.
 */
object BookmarkSync {
    private const val LONG_FORM_THRESHOLD_MS = 20 * 60_000L
    private const val SAVE_INTERVAL_MS = 30_000L
    private const val NEAR_END_MARGIN_MS = 15_000L
    private const val MIN_RESUMABLE_POSITION_MS = 10_000L

    private var lastSongId: String? = null
    private var resumedForSongId: String? = null
    private var lastSaveAt = 0L

    fun start(scope: CoroutineScope) {
        scope.launch {
            combine(AppState.player.state, AppState.player.positionMs) { s, pos ->
                Triple(s.currentSong, s.durationMs, pos)
            }.collect { (song, durationMs, positionMs) ->
                val client = AppState.client.value ?: return@collect
                if (song == null) {
                    lastSongId = null
                    return@collect
                }

                if (song.id != lastSongId) {
                    lastSongId = song.id
                    lastSaveAt = 0L
                }

                // Duration not known yet (fires right after a track change) or genuinely short —
                // either way, nothing to do until it settles above the long-form threshold.
                if (durationMs < LONG_FORM_THRESHOLD_MS) return@collect

                if (resumedForSongId != song.id) {
                    resumedForSongId = song.id
                    val bookmark = client.getBookmarks().firstOrNull { it.entry?.id == song.id }
                    if (bookmark != null && bookmark.position in MIN_RESUMABLE_POSITION_MS until (durationMs - NEAR_END_MARGIN_MS)) {
                        AppState.player.seekTo(bookmark.position)
                    }
                    return@collect
                }

                val now = System.currentTimeMillis()
                if (now - lastSaveAt < SAVE_INTERVAL_MS) return@collect
                lastSaveAt = now

                if (positionMs >= durationMs - NEAR_END_MARGIN_MS) {
                    client.deleteBookmark(song.id)
                } else if (positionMs > MIN_RESUMABLE_POSITION_MS) {
                    client.createBookmark(song.id, positionMs)
                }
            }
        }
    }
}
