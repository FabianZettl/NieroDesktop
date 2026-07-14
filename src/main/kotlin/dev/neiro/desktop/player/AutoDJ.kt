package dev.neiro.desktop.player

import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.prefs.DesktopPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/**
 * When enabled, keeps playback going past the end of the queue by fetching tracks
 * similar to the last queued song and appending them — a "radio" / infinite-queue mode.
 * Only kicks in with repeat off (repeat-all/one already never run out on their own).
 */
object AutoDJ {
    fun start(scope: CoroutineScope) {
        AppState.player.state
            .map { s -> Triple(s.currentSong?.id, s.queueIndex == s.queue.lastIndex && s.queue.isNotEmpty(), s.repeatMode) }
            .distinctUntilChanged()
            .onEach { (songId, isLastTrack, repeatMode) ->
                if (songId == null || !isLastTrack || repeatMode != 0) return@onEach
                if (!DesktopPreferences.prefs.value.autoDjEnabled) return@onEach
                val client = AppState.client.value ?: return@onEach

                val existingIds = AppState.player.state.value.queue.map { it.id }.toSet()
                val similar = client.getSimilarSongs(songId, count = 20)
                    .filter { it.id !in existingIds }
                    .take(10)
                if (similar.isNotEmpty()) AppState.player.appendToQueue(similar)
            }
            .launchIn(scope)
    }
}
