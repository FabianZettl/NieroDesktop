package dev.neiro.desktop.data.api

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import kotlin.random.Random

class SubsonicClient(
    private val serverUrl: String,
    private val username: String,
    private val password: String
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val http = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(json)
        }
    }

    private fun authParams(): Map<String, String> {
        val salt = Random.nextBytes(6).joinToString("") { "%02x".format(it) }
        val token = md5(password + salt)
        return mapOf(
            "u" to username,
            "t" to token,
            "s" to salt,
            "v" to "1.16.1",
            "c" to "neiro-desktop",
            "f" to "json"
        )
    }

    private fun md5(input: String): String =
        MessageDigest.getInstance("MD5")
            .digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }

    private suspend fun get(endpoint: String, params: Map<String, String> = emptyMap()): SubsonicResponse =
        get(endpoint, params.toList())

    /** List-based overload — needed for params that repeat (e.g. songId=x&songId=y). */
    private suspend fun get(endpoint: String, params: List<Pair<String, String>>): SubsonicResponse {
        val allParams = authParams().toList() + params
        val url = "${serverUrl.trimEnd('/')}/rest/$endpoint"
        val resp: SubsonicApiResponse = http.get(url) {
            allParams.forEach { (k, v) -> parameter(k, v) }
        }.body()
        return resp.response
    }

    suspend fun ping(): Boolean = runCatching {
        get("ping").status == "ok"
    }.getOrElse { false }

    suspend fun getAlbumList(type: String = "newest", size: Int = 20, offset: Int = 0): List<AlbumDto> =
        runCatching {
            get("getAlbumList2", mapOf("type" to type, "size" to "$size", "offset" to "$offset"))
                .albumList2?.album ?: emptyList()
        }.getOrElse { emptyList() }

    suspend fun getAlbum(id: String): AlbumDto? = runCatching {
        get("getAlbum", mapOf("id" to id)).album
    }.getOrNull()

    suspend fun getArtists(): List<ArtistIndexEntry> = runCatching {
        get("getArtists").artists?.index?.flatMap { it.artist } ?: emptyList()
    }.getOrElse { emptyList() }

    suspend fun getArtist(id: String): ArtistWithAlbums? = runCatching {
        get("getArtist", mapOf("id" to id)).artist
    }.getOrNull()

    suspend fun search(query: String): SearchResult = runCatching {
        get("search3", mapOf(
            "query" to query,
            "artistCount" to "5",
            "albumCount" to "10",
            "songCount" to "20"
        )).searchResult3 ?: SearchResult()
    }.getOrElse { SearchResult() }

    suspend fun getPlaylists(): List<PlaylistDto> = runCatching {
        get("getPlaylists").playlists?.playlist ?: emptyList()
    }.getOrElse { emptyList() }

    suspend fun getPlaylist(id: String): PlaylistDto? = runCatching {
        get("getPlaylist", mapOf("id" to id)).playlist
    }.getOrNull()

    suspend fun createPlaylist(name: String, songIds: List<String> = emptyList()): PlaylistDto? = runCatching {
        val params = buildList {
            add("name" to name)
            songIds.forEach { add("songId" to it) }
        }
        get("createPlaylist", params).playlist
    }.getOrNull()

    suspend fun deletePlaylist(id: String): Boolean = runCatching {
        get("deletePlaylist", mapOf("id" to id)).status == "ok"
    }.getOrElse { false }

    suspend fun renamePlaylist(id: String, name: String): Boolean = runCatching {
        get("updatePlaylist", mapOf("playlistId" to id, "name" to name)).status == "ok"
    }.getOrElse { false }

    suspend fun addToPlaylist(id: String, songIds: List<String>): Boolean = runCatching {
        val params = buildList {
            add("playlistId" to id)
            songIds.forEach { add("songIdToAdd" to it) }
        }
        get("updatePlaylist", params).status == "ok"
    }.getOrElse { false }

    /** [songIndexes] are 0-based positions within the playlist's current track list. */
    suspend fun removeFromPlaylist(id: String, songIndexes: List<Int>): Boolean = runCatching {
        val params = buildList {
            add("playlistId" to id)
            songIndexes.forEach { add("songIndexToRemove" to it.toString()) }
        }
        get("updatePlaylist", params).status == "ok"
    }.getOrElse { false }

    fun streamUrl(songId: String, maxBitRate: Int = 0, format: String? = null): String {
        val salt = "desktopstream"
        val token = md5(password + salt)
        val base = "${serverUrl.trimEnd('/')}/rest/stream"
        val params = buildString {
            append("?id=").append(songId)
            append("&u=").append(username)
            append("&t=").append(token)
            append("&s=").append(salt)
            append("&v=1.16.1&c=neiro-desktop&f=json")
            if (maxBitRate > 0) append("&maxBitRate=").append(maxBitRate)
            if (!format.isNullOrBlank() && format != "original") append("&format=").append(format)
        }
        return base + params
    }

    suspend fun getSong(id: String): dev.neiro.desktop.data.api.SongDto? = runCatching {
        get("getSong", mapOf("id" to id)).song
    }.getOrNull()

    fun coverArtUrl(coverArtId: String, size: Int = 300): String {
        val salt = "coverartdesktop"
        val token = md5(password + salt)
        return "${serverUrl.trimEnd('/')}/rest/getCoverArt" +
            "?id=$coverArtId&size=$size" +
            "&u=$username&t=$token&s=$salt" +
            "&v=1.16.1&c=neiro-desktop&f=json"
    }

    suspend fun getStarred(): StarredResult = runCatching {
        get("getStarred2").starred2 ?: StarredResult()
    }.getOrElse { StarredResult() }

    suspend fun star(id: String): Boolean = runCatching {
        get("star", mapOf("id" to id)).status == "ok"
    }.getOrElse { false }

    suspend fun unstar(id: String): Boolean = runCatching {
        get("unstar", mapOf("id" to id)).status == "ok"
    }.getOrElse { false }

    suspend fun getGenres(): List<GenreDto> = runCatching {
        get("getGenres").genres?.genres ?: emptyList()
    }.getOrElse { emptyList() }

    suspend fun getRadioStations(): List<RadioStationDto> = runCatching {
        get("getInternetRadioStations").internetRadioStations?.stations ?: emptyList()
    }.getOrElse { emptyList() }

    suspend fun getAlbumsByGenre(genre: String, size: Int = 100): List<AlbumDto> = runCatching {
        get("getAlbumList2", mapOf("type" to "byGenre", "genre" to genre, "size" to "$size"))
            .albumList2?.album ?: emptyList()
    }.getOrElse { emptyList() }

    suspend fun getSimilarSongs(songId: String, count: Int = 30): List<SongDto> = runCatching {
        get("getSimilarSongs2", mapOf("id" to songId, "count" to "$count"))
            .similarSongs2?.song ?: emptyList()
    }.getOrElse { emptyList() }

    suspend fun getLyrics(songId: String): StructuredLyrics? = runCatching {
        val all = get("getLyricsBySongId", mapOf("id" to songId))
            .lyricsList?.structuredLyrics ?: return@runCatching null
        // Prefer synced lyrics, fall back to unsynced
        all.firstOrNull { it.synced } ?: all.firstOrNull()
    }.getOrNull()

    // ── Bookmarks (resume position) — foundation for audiobook/long-form "continue listening" ──

    suspend fun getBookmarks(): List<BookmarkDto> = runCatching {
        get("getBookmarks").bookmarks?.bookmark ?: emptyList()
    }.getOrElse { emptyList() }

    suspend fun createBookmark(songId: String, positionMs: Long, comment: String? = null): Boolean = runCatching {
        val params = buildList {
            add("id" to songId)
            add("position" to "$positionMs")
            comment?.let { add("comment" to it) }
        }
        get("createBookmark", params).status == "ok"
    }.getOrElse { false }

    suspend fun deleteBookmark(songId: String): Boolean = runCatching {
        get("deleteBookmark", mapOf("id" to songId)).status == "ok"
    }.getOrElse { false }

    fun close() = http.close()
}
