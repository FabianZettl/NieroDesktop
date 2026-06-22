package dev.neiro.desktop.util

import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.InetAddress
import java.net.NetworkInterface
import kotlin.random.Random

@Serializable
data class QrSyncPayload(
    val serverUrl: String,
    val username: String,
    val password: String,
    val homeSectionsJson: String = ""
)

/** State pushed to the UI once the mobile sends credentials. */
sealed class SyncState {
    object Idle : SyncState()
    object Waiting : SyncState()
    data class Received(val payload: QrSyncPayload) : SyncState()
    data class Error(val msg: String) : SyncState()
}

/**
 * Starts a local HTTP server on a random high port.
 * The QR code encodes:  http://<local-ip>:<port>/sync?token=<token>
 * The Neiro Android app POSTs QrSyncPayload JSON to /sync with the token.
 */
class QrSyncServer {
    val port: Int = (49152..65535).random()
    private val token: String = Random.nextBytes(12).joinToString("") { "%02x".format(it) }

    private val _state = MutableStateFlow<SyncState>(SyncState.Idle)
    val state: StateFlow<SyncState> = _state

    private var server: EmbeddedServer<*, *>? = null

    fun qrContent(): String {
        val prefs = dev.neiro.desktop.data.prefs.DesktopPreferences.prefs.value
        val connectToken = dev.neiro.desktop.data.prefs.DesktopPreferences.ensureConnectToken()
        return buildString {
            append("neiro-sync://sync")
            append("?host=${localIp()}")
            append("&port=$port")
            append("&token=$token")
            // Embed Neiro Connect address so mobile auto-configures on first QR scan
            append("&connectPort=${prefs.connectPort}")
            append("&connectToken=$connectToken")
        }
    }

    fun start() {
        _state.value = SyncState.Waiting
        server = embeddedServer(CIO, port = port) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            routing {
                post("/sync") {
                    val sentToken = call.request.queryParameters["token"]
                    if (sentToken != token) {
                        call.respond(io.ktor.http.HttpStatusCode.Forbidden, "invalid token")
                        return@post
                    }
                    val payload = runCatching { call.receive<QrSyncPayload>() }.getOrNull()
                    if (payload == null) {
                        call.respond(io.ktor.http.HttpStatusCode.BadRequest, "bad payload")
                        _state.value = SyncState.Error("Invalid payload from mobile")
                        return@post
                    }
                    call.respond(io.ktor.http.HttpStatusCode.OK, "ok")
                    // Persist sections JSON so desktop HomeScreen picks it up immediately
                    if (payload.homeSectionsJson.isNotBlank()) {
                        val existing = dev.neiro.desktop.data.prefs.DesktopPreferences.prefs.value
                        dev.neiro.desktop.data.prefs.DesktopPreferences.save(
                            existing.copy(homeSectionsJson = payload.homeSectionsJson)
                        )
                    }
                    _state.value = SyncState.Received(payload)
                    stop()
                }
            }
        }.start(wait = false)
    }

    fun stop() {
        server?.stop(500, 1000)
        server = null
    }

    private fun localIp(): String = runCatching {
        val virtualPrefixes = listOf(
            "waydroid", "docker", "virbr", "veth", "br-",
            "vmnet", "vboxnet", "tun", "tap", "tailscale", "wg"
        )
        val candidates = NetworkInterface.getNetworkInterfaces().toList()
            .filter { iface ->
                iface.isUp && !iface.isLoopback && !iface.isVirtual &&
                    virtualPrefixes.none { iface.name.startsWith(it) }
            }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<java.net.Inet4Address>()
            .filter { !it.isLoopbackAddress }
            .map { it.hostAddress ?: "" }
            .filter { it.isNotBlank() }

        // Prefer typical LAN ranges: 192.168.x.x > 10.x.x.x > anything else
        candidates.firstOrNull { it.startsWith("192.168.") }
            ?: candidates.firstOrNull { it.startsWith("10.") }
            ?: candidates.firstOrNull()
            ?: InetAddress.getLocalHost().hostAddress
    }.getOrElse { "127.0.0.1" }
}
