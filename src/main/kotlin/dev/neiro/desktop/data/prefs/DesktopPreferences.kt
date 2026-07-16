package dev.neiro.desktop.data.prefs

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.random.Random

@Serializable
data class DeviceProfile(
    val id: String,
    val name: String = "My Device",
    val photoPath: String? = null,          // absolute path to a user-picked image, shown as an avatar
    val devicePath: String = "",
    val folderTemplate: String = "{albumArtist}/{album}/{title}",
    val convertFormat: String = "mp3",       // "original", "mp3", "ogg", "opus"
    val convertBitrate: Int = 192,           // kbps (when format != original)
    val convertOnlyLossless: Boolean = true, // only transcode lossless source files
    val syncPlaylists: Boolean = true,
    val coverArt: String = "folder"          // "folder" → folder.jpg, "none"
)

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
    // Device sync — one or more named device profiles, each with its own settings.
    val deviceProfiles: List<DeviceProfile> = emptyList(),
    val activeDeviceProfileId: String = "",
    // Legacy single-device fields — read once by DesktopPreferences.load() to migrate
    // into a DeviceProfile the first time an old prefs.json is opened, then unused.
    val devicePath: String = "",
    val deviceFolderTemplate: String = "{albumArtist}/{album}/{title}",
    val deviceConvertFormat: String = "mp3",
    val deviceConvertBitrate: Int = 192,
    val deviceConvertOnlyLossless: Boolean = true,
    val deviceSyncPlaylists: Boolean = true,
    val deviceCoverArt: String = "folder",
    // Rockbox .scrobbler.log import
    val scrobblerLogPath: String = "",
    // Podcasts (client-side: parsed directly from each show's RSS feed, no server support)
    val podcastSubscriptionsJson: String = "",
    // Sleep timer: epoch millis when playback should auto-pause; 0 = inactive
    val sleepTimerEndsAt: Long = 0L,
    // AutoDJ: when the queue runs out, keep playing by queueing similar tracks
    val autoDjEnabled: Boolean = false
) {
    val activeDeviceProfile: DeviceProfile?
        get() = deviceProfiles.firstOrNull { it.id == activeDeviceProfileId } ?: deviceProfiles.firstOrNull()
}

object DesktopPreferences {
    private val file = File(System.getProperty("user.home"), ".config/neiro/prefs.json")
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private val _prefs = MutableStateFlow(load())
    val prefs: StateFlow<DesktopPrefs> = _prefs

    private fun load(): DesktopPrefs {
        if (!file.exists()) return DesktopPrefs()
        val loaded = runCatching { json.decodeFromString<DesktopPrefs>(file.readText()) }
            .getOrElse { DesktopPrefs() }
        return migrateLegacyDeviceProfile(loaded)
    }

    /** One-time migration: turn the old single-device fields into a DeviceProfile. */
    private fun migrateLegacyDeviceProfile(prefs: DesktopPrefs): DesktopPrefs {
        if (prefs.deviceProfiles.isNotEmpty() || prefs.devicePath.isBlank()) return prefs
        val migrated = DeviceProfile(
            id = java.util.UUID.randomUUID().toString(),
            name = "My Device",
            devicePath = prefs.devicePath,
            folderTemplate = prefs.deviceFolderTemplate,
            convertFormat = prefs.deviceConvertFormat,
            convertBitrate = prefs.deviceConvertBitrate,
            convertOnlyLossless = prefs.deviceConvertOnlyLossless,
            syncPlaylists = prefs.deviceSyncPlaylists,
            coverArt = prefs.deviceCoverArt
        )
        val updated = prefs.copy(deviceProfiles = listOf(migrated), activeDeviceProfileId = migrated.id)
        writeToFile(updated) // _prefs isn't initialized yet during load() — file-only write here
        return updated
    }

    private fun writeToFile(prefs: DesktopPrefs) {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(DesktopPrefs.serializer(), prefs))
    }

    fun save(prefs: DesktopPrefs) {
        writeToFile(prefs)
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

    /** Creates a new empty device profile, makes it active, and returns it. */
    fun addDeviceProfile(name: String): DeviceProfile {
        val profile = DeviceProfile(id = java.util.UUID.randomUUID().toString(), name = name)
        save(_prefs.value.copy(
            deviceProfiles = _prefs.value.deviceProfiles + profile,
            activeDeviceProfileId = profile.id
        ))
        return profile
    }

    fun updateDeviceProfile(updated: DeviceProfile) {
        save(_prefs.value.copy(
            deviceProfiles = _prefs.value.deviceProfiles.map { if (it.id == updated.id) updated else it }
        ))
    }

    fun deleteDeviceProfile(id: String) {
        val remaining = _prefs.value.deviceProfiles.filter { it.id != id }
        val newActive = if (_prefs.value.activeDeviceProfileId == id) remaining.firstOrNull()?.id ?: "" else _prefs.value.activeDeviceProfileId
        save(_prefs.value.copy(deviceProfiles = remaining, activeDeviceProfileId = newActive))
    }

    fun setActiveDeviceProfile(id: String) {
        save(_prefs.value.copy(activeDeviceProfileId = id))
    }
}
