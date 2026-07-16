package dev.neiro.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.neiro.desktop.mpris.MprisService
import dev.neiro.desktop.player.AutoDJ
import dev.neiro.desktop.player.BookmarkSync
import dev.neiro.desktop.player.LastFmLovedSync
import dev.neiro.desktop.player.Scrobbler
import dev.neiro.desktop.player.SleepTimer
import dev.neiro.desktop.ui.NeiroApp
import dev.neiro.desktop.ui.handleGlobalKeyEvent
import kotlinx.coroutines.MainScope

fun main() = application {
    val scope = MainScope()
    Scrobbler.start(scope)
    AppState.initConnect(scope)
    MprisService.start(scope)
    SleepTimer.start(scope)
    AutoDJ.start(scope)
    LastFmLovedSync.start(scope)
    BookmarkSync.start(scope)

    val windowState = rememberWindowState(width = 1280.dp, height = 800.dp)

    Window(
        onCloseRequest = {
            Scrobbler.stop()
            dev.neiro.desktop.connect.NeiroConnectServer.stop()
            MprisService.stop()
            AppState.player.release()
            exitApplication()
        },
        title = "Neiro",
        state = windowState,
        onKeyEvent = ::handleGlobalKeyEvent
    ) {
        // NeiroApp manages its own NeiroDesktopTheme (dark/light from prefs)
        NeiroApp()
    }
}
