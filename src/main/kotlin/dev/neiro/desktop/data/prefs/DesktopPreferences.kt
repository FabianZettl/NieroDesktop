package dev.neiro.desktop.data.prefs

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class DesktopPrefs(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val streamingBitrate: Int = 0,
    val lastFmUsername: String = "",
    val lastFmSessionKey: String = "",
    val homeSectionsJson: String = "",
    val lastFmPeriod: String = "1month",
    val isDarkMode: Boolean = true,
    // Device sync
    val devicePath: String = "",
    val deviceFolderTemplate: String = "{artist}/{album}/{track:02d} - {title}",
    val deviceConvertFormat: String = "mp3",       // "original", "mp3", "ogg", "opus"
    val deviceConvertBitrate: Int = 192,            // kbps (when format != original)
    val deviceConvertOnlyLossless: Boolean = true,  // only transcode lossless source files
    val deviceSyncPlaylists: Boolean = true,
    val deviceCoverArt: String = "folder"           // "folder" → folder.jpg, "none"
)

object DesktopPreferences {
    private val file = File(System.getProperty("user.home"), ".config/neiro/prefs.json")
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private val _prefs = MutableStateFlow(load())
    val prefs: StateFlow<DesktopPrefs> = _prefs

    private fun load(): DesktopPrefs {
        if (!file.exists()) return DesktopPrefs()
        return runCatching { json.decodeFromString<DesktopPrefs>(file.readText()) }
            .getOrElse { DesktopPrefs() }
    }

    fun save(prefs: DesktopPrefs) {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(DesktopPrefs.serializer(), prefs))
        _prefs.value = prefs
    }

    fun isConfigured(): Boolean {
        val p = _prefs.value
        return p.serverUrl.isNotBlank() && p.username.isNotBlank() && p.password.isNotBlank()
    }
}
