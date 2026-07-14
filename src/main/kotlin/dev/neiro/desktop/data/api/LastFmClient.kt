package dev.neiro.desktop.data.api

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.math.BigInteger
import java.security.MessageDigest
import java.util.Properties

// ── Response models ───────────────────────────────────────────────────────────

@Serializable data class LfmArtistRef(val name: String = "")
@Serializable data class LfmImage(val text: String = "", val size: String = "") {
    val url get() = text
}

@Serializable
data class LfmTrack(
    val name: String = "",
    val artist: LfmArtistRef = LfmArtistRef(),
    @SerialName("playcount") val playCount: String = "0",
    val image: List<LfmImage> = emptyList()
) {
    val imageUrl get() = image.lastOrNull { it.size == "large" }?.url ?: image.lastOrNull()?.url ?: ""
    val playCountLong get() = playCount.toLongOrNull() ?: 0L
}

@Serializable data class LfmTopTracksInner(val track: List<LfmTrack> = emptyList())
@Serializable data class LfmTopTracksResponse(val toptracks: LfmTopTracksInner = LfmTopTracksInner())

@Serializable
data class LfmAlbum(
    val name: String = "",
    val artist: LfmArtistRef = LfmArtistRef(),
    @SerialName("playcount") val playCount: String = "0",
    val image: List<LfmImage> = emptyList()
) {
    val imageUrl get() = image.lastOrNull { it.size == "large" }?.url ?: ""
    val playCountInt get() = playCount.toIntOrNull() ?: 0
}

@Serializable data class LfmTopAlbumsInner(val album: List<LfmAlbum> = emptyList())
@Serializable data class LfmTopAlbumsResponse(val topalbums: LfmTopAlbumsInner = LfmTopAlbumsInner())

@Serializable
data class LfmArtist(
    val name: String = "",
    @SerialName("playcount") val playCount: String = "0",
    val image: List<LfmImage> = emptyList()
) {
    val imageUrl get() = image.lastOrNull { it.size == "large" }?.url ?: ""
    val playCountInt get() = playCount.toIntOrNull() ?: 0
}

@Serializable data class LfmTopArtistsInner(val artist: List<LfmArtist> = emptyList())
@Serializable data class LfmTopArtistsResponse(val topartists: LfmTopArtistsInner = LfmTopArtistsInner())

@Serializable data class LfmLovedTrack(val name: String = "", val artist: LfmArtistRef = LfmArtistRef())
@Serializable data class LfmLovedAttr(val page: String = "1", val totalPages: String = "1")
@Serializable data class LfmLovedTracksInner(val track: List<LfmLovedTrack> = emptyList(), @SerialName("@attr") val attr: LfmLovedAttr = LfmLovedAttr())
@Serializable data class LfmLovedTracksResponse(val lovedtracks: LfmLovedTracksInner = LfmLovedTracksInner())

@Serializable data class LfmSession(val key: String = "", val name: String = "")
@Serializable data class LfmSessionResponse(val session: LfmSession? = null)
@Serializable data class LfmTokenResponse(val token: String? = null)

/** A single scrobble ready to submit — e.g. parsed from a Rockbox .scrobbler.log entry. */
data class ScrobbleEntry(
    val trackName: String,
    val artistName: String,
    val albumName: String?,
    val timestamp: Long,      // unix seconds when playback started
    val durationSecs: Int?
)

// ── Client ────────────────────────────────────────────────────────────────────

private const val BASE = "https://ws.audioscrobbler.com/2.0/"

/**
 * Last.fm API credentials — never hardcoded. Get your own free key at
 * https://www.last.fm/api/account/create and provide it via either:
 *   - env vars NEIRO_LASTFM_API_KEY / NEIRO_LASTFM_API_SECRET, or
 *   - ~/.config/neiro/lastfm.properties with `apiKey=` and `apiSecret=` lines
 * Last.fm features are simply unavailable (login fails gracefully) if unset.
 */
private val lastFmCredentials: Pair<String, String> by lazy {
    val envKey = System.getenv("NEIRO_LASTFM_API_KEY")
    val envSecret = System.getenv("NEIRO_LASTFM_API_SECRET")
    if (!envKey.isNullOrBlank() && !envSecret.isNullOrBlank()) return@lazy envKey to envSecret

    val file = File(System.getProperty("user.home"), ".config/neiro/lastfm.properties")
    if (file.isFile) {
        val props = Properties().apply { file.inputStream().use { load(it) } }
        val key = props.getProperty("apiKey").orEmpty()
        val secret = props.getProperty("apiSecret").orEmpty()
        if (key.isNotBlank() && secret.isNotBlank()) return@lazy key to secret
    }
    "" to ""
}

val LASTFM_API_KEY: String get() = lastFmCredentials.first
val LASTFM_API_SECRET: String get() = lastFmCredentials.second

class LastFmClient {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http = HttpClient(CIO) {
        install(ContentNegotiation) { json(json) }
    }

    private fun md5(input: String): String =
        BigInteger(1, MessageDigest.getInstance("MD5").digest(input.toByteArray()))
            .toString(16).padStart(32, '0')

    private fun apiSig(params: Map<String, String>): String {
        val sorted = params.entries.sortedBy { it.key }
            .joinToString("") { "${it.key}${it.value}" }
        return md5(sorted + LASTFM_API_SECRET)
    }

    /** Step 1: get a short-lived auth token */
    suspend fun getAuthToken(): String? = runCatching {
        val params = mapOf("method" to "auth.getToken", "api_key" to LASTFM_API_KEY)
        val sig = apiSig(params)
        http.get(BASE) {
            params.forEach { (k, v) -> parameter(k, v) }
            parameter("api_sig", sig)
            parameter("format", "json")
        }.body<LfmTokenResponse>().token
    }.getOrNull()

    /** Step 2: URL the user must visit to authorize */
    fun authUrl(token: String) =
        "https://www.last.fm/api/auth/?api_key=$LASTFM_API_KEY&token=$token"

    /** Step 3: exchange token for session key (call after user authorized in browser) */
    suspend fun getSession(token: String): Pair<String, String>? = runCatching {
        val params = mapOf("method" to "auth.getSession", "api_key" to LASTFM_API_KEY, "token" to token)
        val sig = apiSig(params)
        val resp = http.get(BASE) {
            params.forEach { (k, v) -> parameter(k, v) }
            parameter("api_sig", sig)
            parameter("format", "json")
        }.body<LfmSessionResponse>()
        resp.session?.let { it.name to it.key }
    }.getOrNull()

    suspend fun getTopTracks(username: String, period: String = "1month", limit: Int = 20): List<LfmTrack> =
        runCatching {
            http.get(BASE) {
                parameter("method",   "user.getTopTracks")
                parameter("user",     username)
                parameter("period",   period)
                parameter("limit",    limit)
                parameter("api_key",  LASTFM_API_KEY)
                parameter("format",   "json")
            }.body<LfmTopTracksResponse>().toptracks.track
        }.getOrElse { emptyList() }

    suspend fun getTopAlbums(username: String, period: String = "1month", limit: Int = 20): List<LfmAlbum> =
        runCatching {
            http.get(BASE) {
                parameter("method",   "user.getTopAlbums")
                parameter("user",     username)
                parameter("period",   period)
                parameter("limit",    limit)
                parameter("api_key",  LASTFM_API_KEY)
                parameter("format",   "json")
            }.body<LfmTopAlbumsResponse>().topalbums.album
        }.getOrElse { emptyList() }

    // ── Artist info ───────────────────────────────────────────────────────────

    @Serializable
    data class LfmTag(val name: String = "")
    @Serializable data class LfmTagsWrapper(val tag: List<LfmTag> = emptyList())
    @Serializable data class LfmArtistStats(
        val listeners: String = "0",
        val playcount: String = "0",
        val userplaycount: String = "0"
    )
    @Serializable data class LfmBio(val content: String = "", val summary: String = "")
    @Serializable data class LfmArtistInfo(
        val name: String = "",
        val image: List<LfmImage> = emptyList(),
        val tags: LfmTagsWrapper = LfmTagsWrapper(),
        val stats: LfmArtistStats = LfmArtistStats(),
        val bio: LfmBio = LfmBio(),
        val url: String = ""
    ) {
        val imageUrl get() = image.lastOrNull { it.size == "large" || it.size == "extralarge" }?.url
            ?: image.lastOrNull()?.url ?: ""
        val biography get() = bio.content.ifBlank { bio.summary }
            .replace(Regex("<a [^>]+>.*?</a>"), "")
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'").trim()
    }
    @Serializable data class LfmArtistInfoResponse(val artist: LfmArtistInfo? = null)

    suspend fun getArtistInfo(artistName: String, username: String = ""): LfmArtistInfo? = runCatching {
        http.get(BASE) {
            parameter("method",  "artist.getInfo")
            parameter("artist",  artistName)
            parameter("api_key", LASTFM_API_KEY)
            parameter("format",  "json")
            if (username.isNotBlank()) parameter("username", username)
        }.body<LfmArtistInfoResponse>().artist
    }.getOrNull()

    suspend fun getArtistTopTracks(artistName: String, limit: Int = 10): List<LfmTrack> = runCatching {
        http.get(BASE) {
            parameter("method",  "artist.getTopTracks")
            parameter("artist",  artistName)
            parameter("limit",   limit)
            parameter("api_key", LASTFM_API_KEY)
            parameter("format",  "json")
        }.body<LfmTopTracksResponse>().toptracks.track
    }.getOrElse { emptyList() }

    // ── Album info (track play counts) ───────────────────────────────────────

    @Serializable data class LfmAlbumTrack(
        val name: String = "",
        @SerialName("@attr") val attr: LfmTrackAttr = LfmTrackAttr(),
        val duration: String = "0"
    )
    @Serializable data class LfmTrackAttr(val rank: String = "0")
    @Serializable data class LfmAlbumTracklist(val track: List<LfmAlbumTrack> = emptyList())
    @Serializable data class LfmAlbumInfo(
        val name: String = "",
        val tracks: LfmAlbumTracklist = LfmAlbumTracklist(),
        val userplaycount: String = "0"
    )
    @Serializable data class LfmAlbumInfoResponse(val album: LfmAlbumInfo? = null)

    suspend fun getAlbumInfo(albumName: String, artistName: String, username: String = ""): LfmAlbumInfo? =
        runCatching {
            http.get(BASE) {
                parameter("method",  "album.getInfo")
                parameter("album",   albumName)
                parameter("artist",  artistName)
                parameter("api_key", LASTFM_API_KEY)
                parameter("format",  "json")
                if (username.isNotBlank()) parameter("username", username)
            }.body<LfmAlbumInfoResponse>().album
        }.getOrNull()

    // ── Per-track user play count ─────────────────────────────────────────────

    @Serializable data class LfmTrackUserInfo(val userplaycount: String = "0")
    @Serializable data class LfmTrackUserInfoWrapper(val track: LfmTrackUserInfo? = null)

    suspend fun getUserPlayCountForTrack(trackName: String, artistName: String, username: String): Long =
        runCatching {
            http.get(BASE) {
                parameter("method",   "track.getInfo")
                parameter("track",    trackName)
                parameter("artist",   artistName)
                parameter("username", username)
                parameter("api_key",  LASTFM_API_KEY)
                parameter("format",   "json")
            }.body<LfmTrackUserInfoWrapper>().track?.userplaycount?.toLongOrNull() ?: 0L
        }.getOrElse { 0L }

    // ── Love / unlove track ───────────────────────────────────────────────────

    // ── Scrobbling ────────────────────────────────────────────────────────────

    suspend fun updateNowPlaying(
        trackName: String,
        artistName: String,
        albumName: String?,
        durationSecs: Int?,
        sessionKey: String
    ): Boolean = runCatching {
        val params = buildMap {
            put("method",  "track.updateNowPlaying")
            put("track",   trackName)
            put("artist",  artistName)
            put("api_key", LASTFM_API_KEY)
            put("sk",      sessionKey)
            if (albumName != null) put("album", albumName)
            if (durationSecs != null) put("duration", durationSecs.toString())
        }
        http.post(BASE) {
            params.forEach { (k, v) -> parameter(k, v) }
            parameter("api_sig", apiSig(params))
            parameter("format", "json")
        }
        true
    }.getOrElse { false }

    suspend fun scrobble(
        trackName: String,
        artistName: String,
        albumName: String?,
        timestamp: Long,      // unix seconds when playback started
        durationSecs: Int?,
        sessionKey: String
    ): Boolean = runCatching {
        val params = buildMap {
            put("method",    "track.scrobble")
            put("track",     trackName)
            put("artist",    artistName)
            put("timestamp", timestamp.toString())
            put("api_key",   LASTFM_API_KEY)
            put("sk",        sessionKey)
            if (albumName != null) put("album", albumName)
            if (durationSecs != null) put("duration", durationSecs.toString())
        }
        http.post(BASE) {
            params.forEach { (k, v) -> parameter(k, v) }
            parameter("api_sig", apiSig(params))
            parameter("format", "json")
        }
        true
    }.getOrElse { false }

    /** Submits up to 50 scrobbles in a single API call (Last.fm's batch limit). */
    suspend fun scrobbleBatch(entries: List<ScrobbleEntry>, sessionKey: String): Boolean = runCatching {
        require(entries.size <= 50) { "Last.fm accepts at most 50 scrobbles per batch" }
        val params = buildMap {
            put("method",  "track.scrobble")
            put("api_key", LASTFM_API_KEY)
            put("sk",      sessionKey)
            entries.forEachIndexed { i, e ->
                put("artist[$i]",    e.artistName)
                put("track[$i]",     e.trackName)
                put("timestamp[$i]", e.timestamp.toString())
                if (!e.albumName.isNullOrBlank()) put("album[$i]", e.albumName)
                if (e.durationSecs != null && e.durationSecs > 0) put("duration[$i]", e.durationSecs.toString())
            }
        }
        http.post(BASE) {
            params.forEach { (k, v) -> parameter(k, v) }
            parameter("api_sig", apiSig(params))
            parameter("format", "json")
        }
        true
    }.getOrElse { false }

    suspend fun loveTrack(trackName: String, artistName: String, sessionKey: String): Boolean =
        runCatching {
            val params = mapOf("method" to "track.love", "track" to trackName, "artist" to artistName, "api_key" to LASTFM_API_KEY, "sk" to sessionKey)
            http.post(BASE) {
                params.forEach { (k, v) -> parameter(k, v) }
                parameter("api_sig", apiSig(params))
                parameter("format", "json")
            }
            true
        }.getOrElse { false }

    suspend fun unloveTrack(trackName: String, artistName: String, sessionKey: String): Boolean =
        runCatching {
            val params = mapOf("method" to "track.unlove", "track" to trackName, "artist" to artistName, "api_key" to LASTFM_API_KEY, "sk" to sessionKey)
            http.post(BASE) {
                params.forEach { (k, v) -> parameter(k, v) }
                parameter("api_sig", apiSig(params))
                parameter("format", "json")
            }
            true
        }.getOrElse { false }

    suspend fun getTopArtists(username: String, period: String = "1month", limit: Int = 20): List<LfmArtist> =
        runCatching {
            http.get(BASE) {
                parameter("method",   "user.getTopArtists")
                parameter("user",     username)
                parameter("period",   period)
                parameter("limit",    limit)
                parameter("api_key",  LASTFM_API_KEY)
                parameter("format",   "json")
            }.body<LfmTopArtistsResponse>().topartists.artist
        }.getOrElse { emptyList() }

    /** All of the user's loved tracks, paginated (capped at [maxPages] × 1000 to bound worst-case size). */
    suspend fun getLovedTracks(username: String, maxPages: Int = 10): List<LfmLovedTrack> = runCatching {
        val all = mutableListOf<LfmLovedTrack>()
        var page = 1
        while (page <= maxPages) {
            val resp = http.get(BASE) {
                parameter("method",  "user.getLovedTracks")
                parameter("user",    username)
                parameter("limit",   1000)
                parameter("page",    page)
                parameter("api_key", LASTFM_API_KEY)
                parameter("format",  "json")
            }.body<LfmLovedTracksResponse>().lovedtracks
            all += resp.track
            val totalPages = resp.attr.totalPages.toIntOrNull() ?: 1
            if (page >= totalPages || resp.track.isEmpty()) break
            page++
        }
        all
    }.getOrElse { emptyList() }

    fun close() = http.close()
}
