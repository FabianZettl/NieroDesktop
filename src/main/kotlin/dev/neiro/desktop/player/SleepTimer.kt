package dev.neiro.desktop.player

import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.prefs.DesktopPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Auto-pauses playback once [DesktopPrefs.sleepTimerEndsAt] is reached. A 1s poll loop
 * (rather than a single scheduled delay) keeps this trivially correct when the user
 * changes or cancels the timer mid-countdown — no rescheduling logic needed.
 */
object SleepTimer {
    fun start(scope: CoroutineScope) {
        scope.launch {
            while (true) {
                val endsAt = DesktopPreferences.prefs.value.sleepTimerEndsAt
                if (endsAt > 0 && System.currentTimeMillis() >= endsAt) {
                    if (AppState.player.state.value.isPlaying) AppState.player.togglePlayPause()
                    DesktopPreferences.save(DesktopPreferences.prefs.value.copy(sleepTimerEndsAt = 0L))
                }
                delay(1000)
            }
        }
    }

    fun set(minutes: Int) {
        DesktopPreferences.save(
            DesktopPreferences.prefs.value.copy(sleepTimerEndsAt = System.currentTimeMillis() + minutes * 60_000L)
        )
    }

    fun cancel() {
        DesktopPreferences.save(DesktopPreferences.prefs.value.copy(sleepTimerEndsAt = 0L))
    }
}
