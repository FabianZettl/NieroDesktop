package dev.neiro.desktop.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import dev.neiro.desktop.AppState

/**
 * Global media-key-style shortcuts, wired to the main [androidx.compose.ui.window.Window]'s
 * onKeyEvent (fires only when nothing in the composition — e.g. a focused TextField —
 * already consumed the key), so typing in search/settings fields is unaffected.
 */
private var lastNonZeroVolume = 80

fun handleGlobalKeyEvent(event: KeyEvent): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val player = AppState.player

    return when (event.key) {
        Key.Spacebar -> { player.togglePlayPause(); true }
        Key.DirectionLeft -> {
            if (event.isCtrlPressed) player.playPrev()
            else player.seekTo((player.state.value.positionMs - 10_000).coerceAtLeast(0))
            true
        }
        Key.DirectionRight -> {
            if (event.isCtrlPressed) player.playNext()
            else player.seekTo((player.state.value.positionMs + 10_000).coerceAtMost(player.state.value.durationMs))
            true
        }
        Key.DirectionUp -> { player.setVolume(player.state.value.volume + 5); true }
        Key.DirectionDown -> { player.setVolume(player.state.value.volume - 5); true }
        Key.M -> {
            val v = player.state.value.volume
            if (v > 0) { lastNonZeroVolume = v; player.setVolume(0) }
            else player.setVolume(lastNonZeroVolume)
            true
        }
        Key.S -> { player.toggleShuffle(); true }
        Key.R -> { player.cycleRepeat(); true }
        Key.MediaPlayPause -> { player.togglePlayPause(); true }
        Key.MediaNext -> { player.playNext(); true }
        Key.MediaPrevious -> { player.playPrev(); true }
        Key.MediaStop -> { if (player.state.value.isPlaying) player.togglePlayPause(); true }
        else -> false
    }
}
