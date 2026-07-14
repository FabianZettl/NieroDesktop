package dev.neiro.desktop.connect

import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.prefs.DesktopPreferences
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.CopyOnWriteArraySet

// ── Protocol models (shared with mobile via JSON) ─────────────────────────────

@Serializable
data class RemoteState(
    val type: String = "idle",   // "state" | "idle"
    val songId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val coverArtId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Int = 80,
    val isShuffled: Boolean = false,
    val repeatMode: Int = 0
)

@Serializable
data class ConnectCommand(
    val action: String,  // toggle|play|pause|next|prev|seek|volume|shuffle|repeat
    val value: Long = 0L
)

@Serializable
data class CastPayload(
    val songIds: List<String>,
    val startIndex: Int = 0,
    val startPositionMs: Long = 0L
)

@Serializable
data class HomeLayoutPayload(val homeSectionsJson: String)

@Serializable
data class HomeLayoutPush(val homeSectionsJson: String, val type: String = "homeLayout")

// ── Server ────────────────────────────────────────────────────────────────────

object NeiroConnectServer {
    private var server: EmbeddedServer<*, *>? = null
    private var broadcastJob: Job? = null

    private val sessions = CopyOnWriteArraySet<DefaultWebSocketSession>()
    val connectedClients = MutableStateFlow(0)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    fun start(scope: CoroutineScope) {
        val prefs = DesktopPreferences.prefs.value
        if (!prefs.connectEnabled || prefs.connectToken.isBlank()) return

        stop()

        val port  = prefs.connectPort
        val token = prefs.connectToken

        server = embeddedServer(CIO, port = port) {
            install(ContentNegotiation) { json(json) }
            install(WebSockets)

            routing {
                // ── WebSocket: real-time state push ───────────────────────────
                webSocket("/api/ws") {
                    if (call.request.queryParameters["token"] != token) {
                        close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "invalid token"))
                        return@webSocket
                    }
                    sessions += this
                    connectedClients.value = sessions.size
                    try {
                        outgoing.send(Frame.Text(buildStateJson()))       // immediate snapshot
                        for (frame in incoming) { /* keepalive — ignore */ }
                    } finally {
                        sessions -= this
                        connectedClients.value = sessions.size
                    }
                }

                // ── REST: snapshot ────────────────────────────────────────────
                get("/api/state") {
                    if (call.request.queryParameters["token"] != token) {
                        call.respond(HttpStatusCode.Forbidden); return@get
                    }
                    call.respondText(buildStateJson(), ContentType.Application.Json)
                }

                // ── REST: command from mobile ─────────────────────────────────
                post("/api/control") {
                    if (call.request.queryParameters["token"] != token) {
                        call.respond(HttpStatusCode.Forbidden); return@post
                    }
                    val cmd = runCatching { call.receive<ConnectCommand>() }.getOrElse {
                        call.respond(HttpStatusCode.BadRequest, "bad payload"); return@post
                    }
                    executeCommand(cmd)
                    call.respond(HttpStatusCode.OK, "ok")
                }

                // ── REST: Home layout pushed from mobile ──────────────────────
                post("/api/homeLayout") {
                    if (call.request.queryParameters["token"] != token) {
                        call.respond(HttpStatusCode.Forbidden); return@post
                    }
                    val payload = runCatching { call.receive<HomeLayoutPayload>() }.getOrElse {
                        call.respond(HttpStatusCode.BadRequest, "bad payload"); return@post
                    }
                    if (payload.homeSectionsJson.isNotBlank()) {
                        val cur = DesktopPreferences.prefs.value
                        DesktopPreferences.save(cur.copy(homeSectionsJson = payload.homeSectionsJson))
                    }
                    call.respond(HttpStatusCode.OK, "ok")
                }

                // ── REST: cast songs from mobile ──────────────────────────────
                post("/api/cast") {
                    if (call.request.queryParameters["token"] != token) {
                        call.respond(HttpStatusCode.Forbidden); return@post
                    }
                    val payload = runCatching { call.receive<CastPayload>() }.getOrElse {
                        call.respond(HttpStatusCode.BadRequest, "bad payload"); return@post
                    }
                    call.respond(HttpStatusCode.OK, "ok")
                    scope.launch(Dispatchers.IO) {
                        val client = AppState.client.value ?: return@launch
                        val songs = payload.songIds.mapNotNull { id ->
                            runCatching { client.getSong(id) }.getOrNull()
                        }
                        if (songs.isNotEmpty()) {
                            AppState.player.playQueue(songs, payload.startIndex)
                            if (payload.startPositionMs > 0) {
                                kotlinx.coroutines.delay(300) // wait for VLC to start
                                AppState.player.seekTo(payload.startPositionMs)
                            }
                        }
                    }
                }
            }
        }.start(wait = false)

        // Push state to all connected WebSocket clients whenever player state changes.
        // Throttle position updates to ~1 s to avoid flooding.
        broadcastJob = scope.launch {
            combine(AppState.player.state, AppState.player.positionMs.map { it / 1000 }) { state, posSec -> state to posSec }
                .distinctUntilChanged()
                .collect { _ ->
                    val payload = buildStateJson()
                    val dead = mutableListOf<DefaultWebSocketSession>()
                    sessions.forEach { session ->
                        runCatching { session.outgoing.send(Frame.Text(payload)) }
                            .onFailure { dead += session }
                    }
                    sessions.removeAll(dead.toSet())
                    connectedClients.value = sessions.size
                }
        }
    }

    fun stop() {
        broadcastJob?.cancel()
        broadcastJob = null
        runCatching { server?.stop(200, 500) }
        server = null
        sessions.clear()
        connectedClients.value = 0
    }

    fun restart(scope: CoroutineScope) { stop(); start(scope) }

    /** Pushes the desktop's current Home layout to all connected mobile clients. Returns false if none are connected. */
    suspend fun pushHomeLayout(homeSectionsJson: String): Boolean {
        if (sessions.isEmpty()) return false
        val payload = json.encodeToString(HomeLayoutPush(homeSectionsJson = homeSectionsJson))
        var anySent = false
        val dead = mutableListOf<DefaultWebSocketSession>()
        sessions.forEach { session ->
            runCatching { session.outgoing.send(Frame.Text(payload)) }
                .onSuccess { anySent = true }
                .onFailure { dead += session }
        }
        sessions.removeAll(dead.toSet())
        connectedClients.value = sessions.size
        return anySent
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun buildStateJson(): String {
        val s    = AppState.player.state.value
        val song = s.currentSong
        val state = if (song != null) RemoteState(
            type       = "state",
            songId     = song.id,
            title      = song.title,
            artist     = song.artist ?: "",
            album      = song.album  ?: "",
            coverArtId = song.coverArt,
            isPlaying  = s.isPlaying,
            positionMs = AppState.player.positionMs.value,
            durationMs = s.durationMs,
            volume     = s.volume,
            isShuffled = s.isShuffled,
            repeatMode = s.repeatMode
        ) else RemoteState(type = "idle")
        return json.encodeToString(state)
    }

    private fun executeCommand(cmd: ConnectCommand) {
        val player = AppState.player
        when (cmd.action) {
            "play"    -> { if (!player.state.value.isPlaying) player.togglePlayPause() }
            "pause"   -> { if (player.state.value.isPlaying)  player.togglePlayPause() }
            "toggle"  -> player.togglePlayPause()
            "next"    -> player.playNext()
            "prev"    -> player.playPrev()
            "seek"    -> player.seekTo(cmd.value)
            "volume"  -> player.setVolume(cmd.value.toInt())
            "shuffle" -> player.toggleShuffle()
            "repeat"  -> player.cycleRepeat()
        }
    }
}
