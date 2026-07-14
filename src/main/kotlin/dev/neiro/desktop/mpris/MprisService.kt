package dev.neiro.desktop.mpris

import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.SongDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.Struct
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.Variant

/**
 * MPRIS (freedesktop Media Player Remote Interfacing Specification) support — lets
 * media keys, GNOME/KDE's media OSD, and tools like playerctl see and control Neiro.
 * Runs only on Linux (D-Bus session bus); silently no-ops if unavailable (e.g. no
 * session bus, or running on macOS/Windows).
 */
object MprisService {
    private const val BUS_NAME = "org.mpris.MediaPlayer2.neiro"
    private const val OBJECT_PATH = "/org/mpris/MediaPlayer2"

    private var connection: DBusConnection? = null

    fun start(scope: CoroutineScope) {
        if (!System.getProperty("os.name").orEmpty().contains("Linux", ignoreCase = true)) return
        runCatching {
            val conn = DBusConnectionBuilder.forSessionBus().build()
            conn.exportObject(OBJECT_PATH, MprisObject())
            conn.requestBusName(BUS_NAME)
            connection = conn
        }.onFailure {
            connection = null
        }

        val conn = connection ?: return
        // Push property-change signals whenever playback state changes (song/play-pause only —
        // MPRIS clients poll Position on demand, so we don't need to notify on every tick).
        AppState.player.state
            .map { it.currentSong to it.isPlaying }
            .distinctUntilChanged()
            .onEach { (song, isPlaying) ->
                runCatching { emitPropertiesChanged(conn, song, isPlaying) }
            }
            .launchIn(scope)
    }

    fun stop() {
        runCatching { connection?.disconnect() }
        connection = null
    }

    private fun emitPropertiesChanged(conn: DBusConnection, song: SongDto?, isPlaying: Boolean) {
        val changed = mapOf<String, Variant<*>>(
            "PlaybackStatus" to Variant(if (isPlaying) "Playing" else "Paused"),
            "Metadata" to Variant(buildMetadata(song), "a{sv}")
        )
        conn.sendMessage(
            PropertiesChangedSignal(OBJECT_PATH, "org.mpris.MediaPlayer2.Player", changed, listOf())
        )
    }

    private fun buildMetadata(song: SongDto?): Map<String, Variant<*>> {
        if (song == null) return emptyMap()
        val coverUrl = song.coverArt?.let { AppState.client.value?.coverArtUrl(it, size = 400) }
        return buildMap {
            put("mpris:trackid", Variant(DBusPath("$OBJECT_PATH/track/${song.id.hashCode().let { if (it < 0) -it else it }}")))
            put("xesam:title", Variant(song.title))
            song.artist?.let { put("xesam:artist", Variant(arrayOf(it))) }
            song.album?.let { put("xesam:album", Variant(it)) }
            if (song.duration > 0) put("mpris:length", Variant(song.duration.toLong() * 1_000_000L))
            coverUrl?.let { put("mpris:artUrl", Variant(it)) }
        }
    }

    // ── org.mpris.MediaPlayer2 ───────────────────────────────────────────────────

    @DBusInterfaceName("org.mpris.MediaPlayer2")
    interface MediaPlayer2 : DBusInterface {
        fun Raise()
        fun Quit()
    }

    // ── org.mpris.MediaPlayer2.Player ────────────────────────────────────────────

    @DBusInterfaceName("org.mpris.MediaPlayer2.Player")
    interface MediaPlayer2Player : DBusInterface {
        fun Next()
        fun Previous()
        fun Pause()
        fun PlayPause()
        fun Stop()
        fun Play()
        fun Seek(offsetMicros: Long)
        fun SetPosition(trackId: DBusPath, positionMicros: Long)
    }

    /**
     * A single object implementing both org.mpris.MediaPlayer2 and .Player (plus
     * Properties) — dbus-java only allows one exported Java object per object path,
     * so both interfaces must live on the same class.
     */
    private class MprisObject : MediaPlayer2, MediaPlayer2Player, Properties {
        override fun Raise() {}
        override fun Quit() {}

        override fun Next() { AppState.player.playNext() }
        override fun Previous() { AppState.player.playPrev() }
        override fun Pause() { if (AppState.player.state.value.isPlaying) AppState.player.togglePlayPause() }
        override fun PlayPause() { AppState.player.togglePlayPause() }
        override fun Stop() { if (AppState.player.state.value.isPlaying) AppState.player.togglePlayPause() }
        override fun Play() { if (!AppState.player.state.value.isPlaying) AppState.player.togglePlayPause() }
        override fun Seek(offsetMicros: Long) {
            AppState.player.seekTo((AppState.player.positionMs.value + offsetMicros / 1000).coerceAtLeast(0))
        }
        override fun SetPosition(trackId: DBusPath, positionMicros: Long) {
            AppState.player.seekTo(positionMicros / 1000)
        }

        override fun isRemote(): Boolean = false
        override fun getObjectPath(): String = OBJECT_PATH

        override fun <A> Get(interfaceName: String?, propertyName: String?): A {
            val s = AppState.player.state.value
            @Suppress("UNCHECKED_CAST")
            return when (propertyName) {
                "CanQuit" -> false as A
                "CanRaise" -> false as A
                "HasTrackList" -> false as A
                "Identity" -> "Neiro" as A
                "SupportedUriSchemes" -> emptyArray<String>() as A
                "SupportedMimeTypes" -> emptyArray<String>() as A
                "PlaybackStatus" -> (if (s.isPlaying) "Playing" else "Paused") as A
                "LoopStatus" -> "None" as A
                "Rate" -> 1.0 as A
                "Shuffle" -> s.isShuffled as A
                "Metadata" -> buildMetadata(s.currentSong) as A
                "Volume" -> (s.volume / 100.0) as A
                "Position" -> (AppState.player.positionMs.value * 1000) as A
                "MinimumRate" -> 1.0 as A
                "MaximumRate" -> 1.0 as A
                "CanGoNext" -> true as A
                "CanGoPrevious" -> true as A
                "CanPlay" -> true as A
                "CanPause" -> true as A
                "CanSeek" -> true as A
                "CanControl" -> true as A
                else -> throw UnsupportedOperationException(propertyName)
            }
        }

        override fun <A> Set(interfaceName: String?, propertyName: String?, value: A) {
            when (propertyName) {
                "Volume" -> (value as? Double)?.let { AppState.player.setVolume((it * 100).toInt()) }
            }
        }

        override fun GetAll(interfaceName: String?): MutableMap<String, Variant<*>> {
            if (interfaceName == "org.mpris.MediaPlayer2") {
                return mutableMapOf(
                    "CanQuit" to Variant(false),
                    "CanRaise" to Variant(false),
                    "HasTrackList" to Variant(false),
                    "Identity" to Variant("Neiro"),
                    "SupportedUriSchemes" to Variant(emptyArray<String>()),
                    "SupportedMimeTypes" to Variant(emptyArray<String>())
                )
            }
            val s = AppState.player.state.value
            return mutableMapOf(
                "PlaybackStatus" to Variant(if (s.isPlaying) "Playing" else "Paused"),
                "LoopStatus" to Variant("None"),
                "Rate" to Variant(1.0),
                "Shuffle" to Variant(s.isShuffled),
                "Metadata" to Variant(buildMetadata(s.currentSong), "a{sv}"),
                "Volume" to Variant(s.volume / 100.0),
                "Position" to Variant(AppState.player.positionMs.value * 1000),
                "MinimumRate" to Variant(1.0),
                "MaximumRate" to Variant(1.0),
                "CanGoNext" to Variant(true),
                "CanGoPrevious" to Variant(true),
                "CanPlay" to Variant(true),
                "CanPause" to Variant(true),
                "CanSeek" to Variant(true),
                "CanControl" to Variant(true)
            )
        }
    }

    private class PropertiesChangedSignal(
        path: String,
        private val ifaceName: String,
        private val changed: Map<String, Variant<*>>,
        private val invalidated: List<String>
    ) : DBusSignal(path, "org.freedesktop.DBus.Properties", "PropertiesChanged", "sa{sv}as", ifaceName, changed, invalidated)
}
