package dev.neiro.desktop.data.prefs

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.random.Random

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
    val accentColorMode: String = "dynamic",        // "dynamic" (from album cover) or "static"
    val customAccentColor: Long = 0xFFE5484D,        // ARGB, used when accentColorMode == "static"
    // Neiro Connect (Spotify Connect-like)
    val connectEnabled: Boolean = false,
    val connectPort: Int = 7373,
    val connectToken: String = "",
    // Device sync
    val devicePath: String = "",
    val deviceFolderTemplate: String = "{albumArtist}/{album}/{title}",
    val deviceConvertFormat: String = "mp3",       // "original", "mp3", "ogg", "opus"
    val deviceConvertBitrate: Int = 192,            // kbps (when format != original)
    val deviceConvertOnlyLossless: Boolean = true,  // only transcode lossless source files
    val deviceSyncPlaylists: Boolean = true,
    val deviceCoverArt: String = "folder",          // "folder" → folder.jpg, "none"
    // Rockbox .scrobbler.log import
    val scrobblerLogPath: String = "",
    // Podcasts (client-side: parsed directly from each show's RSS feed, no server support)
    val podcastSubscriptionsJson: String = "",
    // Sleep timer: epoch millis when playback should auto-pause; 0 = inactive
    val sleepTimerEndsAt: Long = 0L,
    // AutoDJ: when the queue runs out, keep playing by queueing similar tracks
    val autoDjEnabled: Boolean = false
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

    /** Ensures a connect token exists — generates and saves one if blank. */
    fun ensureConnectToken(): String {
        val existing = _prefs.value.connectToken
        if (existing.isNotBlank()) return existing
        val token = Random.nextBytes(16).joinToString("") { "%02x".format(it) }
        save(_prefs.value.copy(connectToken = token))
        return token
    }

    fun isConfigured(): Boolean {
        val p = _prefs.value
        return p.serverUrl.isNotBlank() && p.username.isNotBlank() && p.password.isNotBlank()
    }
}
