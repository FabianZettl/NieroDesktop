package dev.neiro.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.neiro.desktop.ui.theme.NieroDesktopTheme
import dev.neiro.desktop.ui.NieroApp

fun main() = application {
    val windowState = rememberWindowState(width = 1280.dp, height = 800.dp)

    Window(
        onCloseRequest = ::exitApplication,
        title = "Neiro",
        state = windowState
    ) {
        NieroDesktopTheme {
            NieroApp()
        }
    }
}
