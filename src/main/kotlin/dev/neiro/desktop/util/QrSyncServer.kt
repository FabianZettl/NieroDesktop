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
    val password: String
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

    fun qrContent(): String = "neiro-sync://sync?host=${localIp()}&port=$port&token=$token"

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
        NetworkInterface.getNetworkInterfaces().toList()
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { !it.isLoopbackAddress && it is java.net.Inet4Address }
            ?.hostAddress
            ?: InetAddress.getLocalHost().hostAddress
    }.getOrElse { "127.0.0.1" }
}
