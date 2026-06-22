package dev.neiro.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.neiro.desktop.player.Scrobbler
import dev.neiro.desktop.ui.NieroApp
import kotlinx.coroutines.MainScope

fun main() = application {
    val scope = MainScope()
    Scrobbler.start(scope)
    AppState.initConnect(scope)

    val windowState = rememberWindowState(width = 1280.dp, height = 800.dp)

    Window(
        onCloseRequest = {
            Scrobbler.stop()
            dev.neiro.desktop.connect.NieroConnectServer.stop()
            AppState.player.release()
            exitApplication()
        },
        title = "Neiro",
        state = windowState
    ) {
        // NieroApp manages its own NieroDesktopTheme (dark/light from prefs)
        NieroApp()
    }
}
