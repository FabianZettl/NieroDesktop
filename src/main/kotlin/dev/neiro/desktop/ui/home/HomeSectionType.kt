package dev.neiro.desktop.ui.home

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// ── Enums — identical to Android ─────────────────────────────────────────────

enum class SectionLayout { SHELF, GRID, LIST }
enum class SectionContentType(val displayName: String) {
    ALBUMS("Albums"), ARTISTS("Artists"), PLAYLISTS("Playlists"),
    TRACKS("Top Tracks"), LOVED_TRACKS("Loved Tracks"), GENRES("Genres"), PODCASTS("Podcasts")
}
enum class DataSource { SUBSONIC, LASTFM }
enum class LastFmPeriod(val apiValue: String) {
    WEEK("7day"), MONTH("1month"), THREE_MONTHS("3month"),
    SIX_MONTHS("6month"), YEAR("12month"), OVERALL("overall")
}
enum class AlbumSortType(val apiType: String) {
    RECENTLY_PLAYED("recent"), RECENTLY_ADDED("newest"), MOST_PLAYED("frequent"),
    ALPHABETICAL("alphabeticalByName"), BY_ARTIST("alphabeticalByArtist"),
    RANDOM("random"), STARRED("starred"), HIGHEST_RATED("highest")
}
enum class ArtistSortType { ALPHABETICAL, ALBUM_COUNT, MOST_PLAYED, RECENTLY_PLAYED, RANDOM }
enum class ItemShape { SQUARE, ROUNDED, CIRCLE, PORTRAIT, WIDE }
enum class ItemSize { SMALL, MEDIUM, LARGE }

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
    val genre: String? = null,
    val artistSortType: ArtistSortType = ArtistSortType.ALPHABETICAL,
    val lastFmPeriod: LastFmPeriod = LastFmPeriod.MONTH,
    val dataSource: DataSource = DataSource.SUBSONIC
)

val DEFAULT_HOME_SECTIONS = listOf(
    HomeSectionConfig("d1", "Recently Played",  SectionContentType.ALBUMS, AlbumSortType.RECENTLY_PLAYED, SectionLayout.SHELF, 20, true),
    HomeSectionConfig("d2", "Recently Added",   SectionContentType.ALBUMS, AlbumSortType.RECENTLY_ADDED,  SectionLayout.SHELF, 20, true),
    HomeSectionConfig("d3", "Most Played",      SectionContentType.ALBUMS, AlbumSortType.MOST_PLAYED,     SectionLayout.SHELF, 20, true),
    HomeSectionConfig("d4", "Playlists",        SectionContentType.PLAYLISTS, AlbumSortType.RECENTLY_ADDED, SectionLayout.SHELF, 20, false),
    HomeSectionConfig("d5", "Artists",          SectionContentType.ARTISTS, AlbumSortType.RECENTLY_ADDED, SectionLayout.SHELF, 20, false),
)

// ── JSON — mirrors the Android SectionConfigJson format exactly ───────────────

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
    val artistSortType: String = "ALPHABETICAL",
    val lastFmPeriod: String = "MONTH",
    val dataSource: String = "SUBSONIC"
)

private val json = Json { ignoreUnknownKeys = true; isLenient = true }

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
            artistSortType = ArtistSortType.entries.find { it.name == s.artistSortType } ?: ArtistSortType.ALPHABETICAL,
            lastFmPeriod   = LastFmPeriod.entries.find { it.name == s.lastFmPeriod } ?: LastFmPeriod.MONTH,
            dataSource     = DataSource.entries.find { it.name == ds } ?: DataSource.SUBSONIC
        )
    }
}.getOrElse { DEFAULT_HOME_SECTIONS }
