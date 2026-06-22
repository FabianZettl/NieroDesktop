package dev.neiro.desktop.ui.home

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// ── Enums ─────────────────────────────────────────────────────────────────────

enum class SectionLayout(val label: String) {
    SHELF("Shelf"),
    GRID("Grid"),
    LIST("List")
}

enum class SectionContentType(val displayName: String) {
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists"),
    TRACKS("Top Tracks"),
    LOVED_TRACKS("Loved Tracks"),
    GENRES("Genres"),
    PODCASTS("Podcasts")
}

enum class DataSource(val displayName: String) {
    SUBSONIC("Library"),
    LASTFM("Last.fm")
}

enum class LastFmPeriod(val displayName: String, val apiValue: String) {
    WEEK("Last 7 days", "7day"),
    MONTH("Last 30 days", "1month"),
    THREE_MONTHS("Last 90 days", "3month"),
    SIX_MONTHS("Last 180 days", "6month"),
    YEAR("Last 365 days", "12month"),
    OVERALL("All time", "overall")
}

enum class AlbumSortType(val displayName: String, val apiType: String) {
    RECENTLY_PLAYED("Recently Played", "recent"),
    RECENTLY_ADDED("Recently Added", "newest"),
    MOST_PLAYED("Most Played", "frequent"),
    ALPHABETICAL("A–Z by Name", "alphabeticalByName"),
    BY_ARTIST("A–Z by Artist", "alphabeticalByArtist"),
    RANDOM("Random", "random"),
    STARRED("Starred", "starred"),
    HIGHEST_RATED("Highest Rated", "highest")
}

enum class ArtistSortType(val displayName: String) {
    ALPHABETICAL("A–Z"),
    ALBUM_COUNT("Most Albums"),
    MOST_PLAYED("Most Played"),
    RECENTLY_PLAYED("Recently Played"),
    RANDOM("Random")
}

enum class ItemShape(val label: String) {
    SQUARE("Square"),
    ROUNDED("Rounded"),
    CIRCLE("Circle"),
    PORTRAIT("Portrait"),
    WIDE("Wide")
}

enum class ItemSize(val label: String) {
    SMALL("Small"),
    MEDIUM("Medium"),
    LARGE("Large")
}

// ── Config ────────────────────────────────────────────────────────────────────

data class HomeSectionConfig(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String = "New Section",
    val contentType: SectionContentType = SectionContentType.ALBUMS,
    val sortType: AlbumSortType = AlbumSortType.RECENTLY_ADDED,
    val layout: SectionLayout = SectionLayout.SHELF,
    val size: Int = 20,
    val enabled: Boolean = true,
    val itemShape: ItemShape = ItemShape.ROUNDED,
    val itemSize: ItemSize = ItemSize.MEDIUM,
    // Album-specific filters
    val genre: String? = null,
    val playedInLastDays: Int? = null,
    val minPlayCount: Int? = null,
    val starredOnly: Boolean = false,
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    // Artist-specific
    val artistSortType: ArtistSortType = ArtistSortType.ALPHABETICAL,
    val artistGenre: String? = null,
    // Last.fm-specific
    val lastFmPeriod: LastFmPeriod = LastFmPeriod.MONTH,
    val dataSource: DataSource = DataSource.SUBSONIC
)

val DEFAULT_HOME_SECTIONS = listOf(
    HomeSectionConfig("d1", "Recently Played",  SectionContentType.ALBUMS, AlbumSortType.RECENTLY_PLAYED, SectionLayout.SHELF, 20, true),
    HomeSectionConfig("d2", "Recently Added",   SectionContentType.ALBUMS, AlbumSortType.RECENTLY_ADDED,  SectionLayout.SHELF, 20, true),
    HomeSectionConfig("d3", "Most Played",      SectionContentType.ALBUMS, AlbumSortType.MOST_PLAYED,     SectionLayout.SHELF, 20, true),
    HomeSectionConfig("d4", "Playlists",        SectionContentType.PLAYLISTS, AlbumSortType.RECENTLY_ADDED, SectionLayout.SHELF, 20, false),
    HomeSectionConfig("d5", "Artists",          SectionContentType.ARTISTS,   AlbumSortType.RECENTLY_ADDED, SectionLayout.SHELF, 20, false),
)

// ── JSON ─────────────────────────────────────────────────────────────────────

@Serializable
private data class SectionConfigJson(
    val id: String = "",
    val title: String = "New Section",
    val contentType: String = "ALBUMS",
    val sortType: String = "RECENTLY_ADDED",
    val layout: String = "SHELF",
    val size: Int = 20,
    val enabled: Boolean = true,
    val itemShape: String = "ROUNDED",
    val itemSize: String = "MEDIUM",
    val genre: String? = null,
    val playedInLastDays: Int? = null,
    val minPlayCount: Int? = null,
    val starredOnly: Boolean = false,
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    val artistSortType: String = "ALPHABETICAL",
    val artistGenre: String? = null,
    val lastFmPeriod: String = "MONTH",
    val dataSource: String = "SUBSONIC"
)

private val json = Json { ignoreUnknownKeys = true; isLenient = true }

fun List<HomeSectionConfig>.toJson(): String = json.encodeToString(
    kotlinx.serialization.builtins.ListSerializer(SectionConfigJson.serializer()),
    map { c ->
        SectionConfigJson(
            id = c.id, title = c.title,
            contentType = c.contentType.name, sortType = c.sortType.name,
            layout = c.layout.name, size = c.size, enabled = c.enabled,
            itemShape = c.itemShape.name, itemSize = c.itemSize.name,
            genre = c.genre, playedInLastDays = c.playedInLastDays,
            minPlayCount = c.minPlayCount, starredOnly = c.starredOnly,
            yearFrom = c.yearFrom, yearTo = c.yearTo,
            artistSortType = c.artistSortType.name, artistGenre = c.artistGenre,
            lastFmPeriod = c.lastFmPeriod.name,
            dataSource = c.dataSource.name
        )
    }
)

fun String.toHomeSectionConfigs(): List<HomeSectionConfig> = runCatching {
    json.decodeFromString<List<SectionConfigJson>>(this).map { s ->
        val (ct, ds) = when (s.contentType) {
            "LASTFM_ARTISTS" -> "ARTISTS" to "LASTFM"
            "LASTFM_ALBUMS"  -> "ALBUMS"  to "LASTFM"
            else             -> s.contentType to s.dataSource
        }
        HomeSectionConfig(
            id          = s.id,
            title       = s.title,
            contentType = SectionContentType.entries.find { it.name == ct } ?: SectionContentType.ALBUMS,
            sortType    = AlbumSortType.entries.find { it.name == s.sortType } ?: AlbumSortType.RECENTLY_ADDED,
            layout      = SectionLayout.entries.find { it.name == s.layout } ?: SectionLayout.SHELF,
            size        = s.size,
            enabled     = s.enabled,
            itemShape   = ItemShape.entries.find { it.name == s.itemShape } ?: ItemShape.ROUNDED,
            itemSize    = ItemSize.entries.find { it.name == s.itemSize } ?: ItemSize.MEDIUM,
            genre       = s.genre,
            playedInLastDays = s.playedInLastDays,
            minPlayCount     = s.minPlayCount,
            starredOnly      = s.starredOnly,
            yearFrom    = s.yearFrom,
            yearTo      = s.yearTo,
            artistSortType   = ArtistSortType.entries.find { it.name == s.artistSortType } ?: ArtistSortType.ALPHABETICAL,
            artistGenre      = s.artistGenre,
            lastFmPeriod     = LastFmPeriod.entries.find { it.name == s.lastFmPeriod } ?: LastFmPeriod.MONTH,
            dataSource       = DataSource.entries.find { it.name == ds } ?: DataSource.SUBSONIC
        )
    }
}.getOrElse { DEFAULT_HOME_SECTIONS }

// ── Summary helper ────────────────────────────────────────────────────────────

fun buildSectionSummary(config: HomeSectionConfig): String {
    val parts = mutableListOf<String>()
    parts += config.contentType.displayName
    val albumLastFm = config.sortType == AlbumSortType.MOST_PLAYED || config.sortType == AlbumSortType.RECENTLY_PLAYED
    val artistLastFm = config.artistSortType == ArtistSortType.MOST_PLAYED || config.artistSortType == ArtistSortType.RECENTLY_PLAYED
    when (config.contentType) {
        SectionContentType.ALBUMS -> {
            if (albumLastFm) {
                parts += "Last.fm · ${config.sortType.displayName} · ${config.lastFmPeriod.displayName}"
            } else {
                parts += config.sortType.displayName
                if (config.genre != null) parts += "Genre: ${config.genre}"
                if (config.starredOnly) parts += "Starred"
                if (config.playedInLastDays != null) parts += "Last ${config.playedInLastDays}d"
                if (config.minPlayCount != null) parts += "${config.minPlayCount}+ plays"
                if (config.yearFrom != null || config.yearTo != null) {
                    parts += "${config.yearFrom ?: "?"}–${config.yearTo ?: "?"}"
                }
            }
        }
        SectionContentType.ARTISTS -> {
            if (artistLastFm) {
                parts += "Last.fm · ${config.artistSortType.displayName} · ${config.lastFmPeriod.displayName}"
            } else {
                parts += config.artistSortType.displayName
                if (config.artistGenre != null) parts += "Genre: ${config.artistGenre}"
            }
        }
        SectionContentType.TRACKS -> {
            parts += "Last.fm · ${config.lastFmPeriod.displayName}"
        }
        else -> {}
    }
    parts += "${config.size} items · ${config.layout.label} · ${config.itemShape.label}"
    return parts.joinToString(" · ")
}
