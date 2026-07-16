package dev.neiro.desktop.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class ItemGenre(val name: String = "")

@Serializable
data class SongDto(
    val id: String = "",
    val title: String = "",
    val album: String? = null,
    val albumId: String? = null,
    val artist: String? = null,
    val artistId: String? = null,
    val albumArtist: String? = null,
    val coverArt: String? = null,
    val duration: Int = 0,
    val track: Int? = null,
    val year: Int? = null,
    val bitRate: Int? = null,
    val suffix: String = "",
    val starred: String? = null
)

@Serializable
data class AlbumDto(
    val id: String = "",
    val name: String = "",
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int = 0,
    val duration: Int = 0,
    val year: Int? = null,
    val genre: String? = null,
    val genres: List<ItemGenre> = emptyList(),
    val song: List<SongDto> = emptyList(),
    val starred: String? = null,
    val playCount: Int? = null
) {
    fun allGenres(): List<String> =
        (genres.map { it.name } + listOfNotNull(genre)).distinct()
}

@Serializable
data class ArtistDto(
    val id: String = "",
    val name: String = "",
    val coverArt: String? = null,
    val albumCount: Int = 0
)

@Serializable
data class ArtistIndexEntry(
    val id: String = "",
    val name: String = "",
    val albumCount: Int = 0,
    val coverArt: String? = null,
    val starred: String? = null
)

@Serializable
data class ArtistIndex(
    val name: String = "",
    val artist: List<ArtistIndexEntry> = emptyList()
)

@Serializable
data class PlaylistDto(
    val id: String = "",
    val name: String = "",
    val songCount: Int = 0,
    val coverArt: String? = null,
    val entry: List<SongDto> = emptyList()
)

@Serializable
data class SearchResult(
    val artist: List<ArtistDto> = emptyList(),
    val album: List<AlbumDto> = emptyList(),
    val song: List<SongDto> = emptyList()
)

// ── Response wrappers ────────────────────────────────────────────────────────

@Serializable data class SubsonicError(val code: Int = 0, val message: String = "")

@Serializable
data class SubsonicResponse(
    val status: String = "",
    val version: String = "",
    val error: SubsonicError? = null,
    // getAlbumList2
    val albumList2: AlbumList2Container? = null,
    // getAlbum
    val album: AlbumDto? = null,
    // getArtists
    val artists: ArtistsContainer? = null,
    // getArtist
    val artist: ArtistWithAlbums? = null,
    // search3
    val searchResult3: SearchResult? = null,
    // getPlaylists
    val playlists: PlaylistsContainer? = null,
    // getPlaylist
    val playlist: PlaylistDto? = null,
    // song
    val song: SongDto? = null,
    // getLyricsBySongId
    val lyricsList: LyricsList? = null,
    // getStarred2
    val starred2: StarredResult? = null,
    // getGenres
    val genres: GenresContainer? = null,
    // getInternetRadioStations
    val internetRadioStations: RadioStationsContainer? = null,
    // getSimilarSongs2
    val similarSongs2: SimilarSongsResult? = null,
    // getBookmarks
    val bookmarks: BookmarksContainer? = null
)

@Serializable
data class BookmarksContainer(val bookmark: List<BookmarkDto> = emptyList())

@Serializable
data class BookmarkDto(
    val position: Long = 0L,   // ms into the track
    val username: String = "",
    val comment: String? = null,
    val created: String? = null,
    val changed: String? = null,
    val entry: SongDto? = null
)

@Serializable
data class SubsonicApiResponse(
    @SerialName("subsonic-response") val response: SubsonicResponse
)

@Serializable
data class AlbumList2Container(val album: List<AlbumDto>? = null)

@Serializable
data class ArtistsContainer(val index: List<ArtistIndex> = emptyList())

@Serializable
data class ArtistWithAlbums(
    val id: String = "",
    val name: String = "",
    val coverArt: String? = null,
    val albumCount: Int = 0,
    val album: List<AlbumDto>? = null
)

@Serializable
data class PlaylistsContainer(val playlist: List<PlaylistDto> = emptyList())

// ── getSimilarSongs2 ──────────────────────────────────────────────────────────

@Serializable
data class SimilarSongsResult(
    val song: List<SongDto> = emptyList()
)

// ── getStarred2 ───────────────────────────────────────────────────────────────

@Serializable
data class StarredResult(
    val song: List<SongDto> = emptyList(),
    val album: List<AlbumDto> = emptyList(),
    val artist: List<ArtistIndexEntry> = emptyList()
)

// ── getGenres ─────────────────────────────────────────────────────────────────

@Serializable
data class GenreDto(
    val value: String = "",
    val songCount: Int = 0,
    val albumCount: Int = 0
)

@Serializable
data class GenresContainer(
    @SerialName("genre") val genres: List<GenreDto> = emptyList()
)

// ── getInternetRadioStations ──────────────────────────────────────────────────

@Serializable
data class RadioStationDto(
    val id: String = "",
    val name: String = "",
    val streamUrl: String = "",
    val homePageUrl: String? = null
)

@Serializable
data class RadioStationsContainer(
    @SerialName("internetRadioStation") val stations: List<RadioStationDto> = emptyList()
)

// ── getLyricsBySongId ─────────────────────────────────────────────────────────

@Serializable
data class LyricsLine(
    val start: Long? = null,   // milliseconds offset, null if unsynced
    val value: String = ""
)

@Serializable
data class StructuredLyrics(
    val displayArtist: String? = null,
    val displayTitle: String? = null,
    val lang: String? = null,
    val offset: Long = 0,
    val synced: Boolean = false,
    val line: List<LyricsLine> = emptyList()
)

@Serializable
data class LyricsList(
    val structuredLyrics: List<StructuredLyrics> = emptyList()
)
