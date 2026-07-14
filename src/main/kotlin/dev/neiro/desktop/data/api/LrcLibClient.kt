package dev.neiro.desktop.data.api

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class LrcLibResponse(
    val trackName: String = "",
    val artistName: String = "",
    val albumName: String? = null,
    val duration: Double = 0.0,
    val instrumental: Boolean = false,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

/**
 * Fallback lyrics source for when the Subsonic/Navidrome server has none for a track
 * (Navidrome only ever reads local embedded tags / .lrc sidecars — it never fetches
 * lyrics itself). LRCLIB (lrclib.net) is free and needs no API key.
 */
class LrcLibClient {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http = HttpClient(CIO) {
        install(ContentNegotiation) { json(json) }
    }

    suspend fun getLyrics(trackName: String, artistName: String, albumName: String?, durationSecs: Int): StructuredLyrics? =
        runCatching {
            val resp: LrcLibResponse = http.get("https://lrclib.net/api/get") {
                parameter("track_name", trackName)
                parameter("artist_name", artistName)
                if (!albumName.isNullOrBlank()) parameter("album_name", albumName)
                if (durationSecs > 0) parameter("duration", durationSecs)
                header("User-Agent", "NeiroDesktop/1.0 (https://github.com/FabianZettl/NeiroDesktop)")
            }.body()

            when {
                !resp.syncedLyrics.isNullOrBlank() -> StructuredLyrics(
                    displayArtist = resp.artistName,
                    displayTitle  = resp.trackName,
                    synced        = true,
                    line          = parseLrc(resp.syncedLyrics)
                )
                !resp.plainLyrics.isNullOrBlank() -> StructuredLyrics(
                    displayArtist = resp.artistName,
                    displayTitle  = resp.trackName,
                    synced        = false,
                    line          = resp.plainLyrics.lines().map { LyricsLine(start = null, value = it) }
                )
                else -> null
            }
        }.getOrNull()

    /** Parses standard LRC format: "[mm:ss.xx] text" per line, into millisecond-offset lines. */
    private fun parseLrc(lrc: String): List<LyricsLine> {
        val timeTag = Regex("""\[(\d{2}):(\d{2})(?:\.(\d{2,3}))?]""")
        return lrc.lines().mapNotNull { raw ->
            val matches = timeTag.findAll(raw).toList()
            if (matches.isEmpty()) return@mapNotNull null
            val text = raw.substring(matches.last().range.last + 1).trim()
            // A line can carry multiple time tags (repeated chorus); emit the first as the anchor.
            val m = matches.first()
            val minutes = m.groupValues[1].toLong()
            val seconds = m.groupValues[2].toLong()
            val fraction = m.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
            val startMs = minutes * 60_000 + seconds * 1_000 + fraction
            LyricsLine(start = startMs, value = text)
        }
    }

    fun close() = http.close()
}
