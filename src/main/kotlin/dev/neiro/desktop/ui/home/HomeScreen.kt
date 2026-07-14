package dev.neiro.desktop.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.AlbumDto
import dev.neiro.desktop.ui.NavigationState
import dev.neiro.desktop.ui.Screen
import dev.neiro.desktop.data.api.ArtistIndexEntry
import dev.neiro.desktop.data.api.PlaylistDto
import dev.neiro.desktop.data.api.SubsonicClient
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroSurfaceHigh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// ── Section items ─────────────────────────────────────────────────────────────

sealed class DesktopSectionItems {
    // scrobbles: albumName.lowercase() -> user play count (only for Last.fm sections)
    data class Albums(val items: List<AlbumDto>, val scrobbles: Map<String, Long> = emptyMap()) : DesktopSectionItems()
    data class Artists(val items: List<ArtistIndexEntry>, val scrobbles: Map<String, Long> = emptyMap()) : DesktopSectionItems()
    data class Playlists(val items: List<PlaylistDto>) : DesktopSectionItems()
    // scrobbles keyed by "artist::title" (lowercase) — only for Last.fm sections
    data class Tracks(val items: List<dev.neiro.desktop.data.api.SongDto>, val scrobbles: Map<String, Long> = emptyMap()) : DesktopSectionItems()
    data class Podcasts(val items: List<Pair<dev.neiro.desktop.data.podcast.PodcastEpisode, dev.neiro.desktop.data.podcast.PodcastSubscription>>) : DesktopSectionItems()
    object Empty : DesktopSectionItems()
    fun isEmpty() = when (this) {
        is Albums    -> items.isEmpty()
        is Artists   -> items.isEmpty()
        is Playlists -> items.isEmpty()
        is Tracks    -> items.isEmpty()
        is Podcasts  -> items.isEmpty()
        is Empty     -> true
    }
}

data class DesktopSection(
    val config: HomeSectionConfig,
    val items: DesktopSectionItems = DesktopSectionItems.Empty,
    val loading: Boolean = true
)

// ── HomeScreen ────────────────────────────────────────────────────────────────

@Composable
fun HomeScreen(
    onAlbumClick: (AlbumDto) -> Unit = {},
    onArtistClick: (ArtistIndexEntry) -> Unit = {}
) {
    val palette = LocalNeiroPalette.current
    val client by AppState.client.collectAsState()
    val prefs by DesktopPreferences.prefs.collectAsState()
    val scope = rememberCoroutineScope()

    val configs = remember(prefs.homeSectionsJson) {
        if (prefs.homeSectionsJson.isNotBlank())
            prefs.homeSectionsJson.toHomeSectionConfigs().filter { it.enabled }
        else
            DEFAULT_HOME_SECTIONS.filter { it.enabled }
    }

    var sections by remember(configs) {
        mutableStateOf(configs.map { DesktopSection(it) })
    }
    var refreshTick by remember { mutableStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }

    LaunchedEffect(client, configs, prefs.lastFmUsername, refreshTick) {
        val c = client ?: return@LaunchedEffect
        sections = configs.map { DesktopSection(it) } // reset to loading state
        val mutex = Mutex()
        configs.forEachIndexed { index, config ->
            scope.launch {
                val items = fetchItems(config, c, prefs.lastFmUsername, config.lastFmPeriod.apiValue)
                mutex.withLock {
                    sections = sections.toMutableList().also {
                        if (index < it.size) it[index] = DesktopSection(config, items, loading = false)
                    }
                }
            }
        }
        refreshing = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.background),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 28.dp, end = 16.dp, top = 28.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Home",
                    color = palette.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { refreshing = true; refreshTick++ },
                    enabled = !refreshing
                ) {
                    if (refreshing) {
                        CircularProgressIndicator(
                            color = palette.textSecondary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Neu laden (Last.fm-Daten)",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = { NavigationState.navigate(Screen.ManageSections) }) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Anpassen",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        sections.forEach { section ->
            item(key = section.config.id) {
                Crossfade(targetState = section.loading, label = "sectionLoading_${section.config.id}") { loading ->
                    when {
                        loading -> ShimmerSection(section.config.title, section.config.layout)
                        section.items.isEmpty() -> Unit
                        else -> SectionBlock(section = section, client = client, onAlbumClick = onAlbumClick, onArtistClick = onArtistClick)
                    }
                }
            }
        }
    }
}

// ── Data fetching ─────────────────────────────────────────────────────────────

private suspend fun fetchItems(
    config: HomeSectionConfig,
    client: SubsonicClient,
    lastFmUsername: String = "",
    lastFmPeriod: String = "1month"
): DesktopSectionItems = runCatching {
    if (config.contentType == SectionContentType.PODCASTS) {
        DesktopSectionItems.Podcasts(dev.neiro.desktop.data.podcast.PodcastRepository.getLatestEpisodes(config.size))
    } else if (config.dataSource == DataSource.LASTFM && lastFmUsername.isNotBlank()) {
        fetchLastFmItems(config, client, lastFmUsername, lastFmPeriod)
    } else {
        when (config.contentType) {
            SectionContentType.ALBUMS ->
                DesktopSectionItems.Albums(client.getAlbumList(config.sortType.apiType, config.size))
            SectionContentType.ARTISTS ->
                DesktopSectionItems.Artists(client.getArtists().take(config.size))
            SectionContentType.PLAYLISTS ->
                DesktopSectionItems.Playlists(client.getPlaylists().take(config.size))
            else -> DesktopSectionItems.Empty
        }
    }
}.getOrElse { DesktopSectionItems.Empty }

private val parentheticalSuffixRegex = Regex("\\s*\\(.*?\\)\\s*")

private suspend fun fetchLastFmItems(
    config: HomeSectionConfig,
    client: SubsonicClient,
    username: String,
    period: String
): DesktopSectionItems {
    val lfm = AppState.lastFm
    return when (config.contentType) {
        SectionContentType.ALBUMS -> {
            // Fetch a buffer beyond config.size since some Last.fm entries won't resolve to a
            // local album (typos, deluxe/remaster suffixes, artist not tagged the same way).
            val topAlbums = lfm.getTopAlbums(username, period, config.size * 3)
            val scrobblesMap = topAlbums.associate { it.name.lowercase() to it.playCountInt.toLong() }
            fun normalize(s: String) = s.lowercase().trim()
                .removePrefix("the ")
                .replace(parentheticalSuffixRegex, "")
                .trim()
            val matched = coroutineScope {
                topAlbums.map { lfmAlbum ->
                    async {
                        val lfmName = lfmAlbum.name
                        val lfmArtist = lfmAlbum.artist.name
                        // Targeted server-side search rather than a capped local-catalog preload —
                        // a fixed-size preload (e.g. "first 500 albums alphabetically") silently
                        // excludes anything past that cutoff in large libraries, so albums whose
                        // names sort late in the alphabet would never be able to match at all.
                        val candidates = (client.search(lfmName).album + client.search("$lfmName $lfmArtist").album)
                            .distinctBy { it.id }
                        candidates.firstOrNull {
                            it.name.equals(lfmName, ignoreCase = true) && it.artist?.equals(lfmArtist, ignoreCase = true) == true
                        } ?: candidates.firstOrNull {
                            normalize(it.name) == normalize(lfmName) && it.artist?.let { a -> normalize(a) == normalize(lfmArtist) } == true
                        } ?: candidates.firstOrNull {
                            normalize(it.name) == normalize(lfmName)
                        } ?: candidates.firstOrNull {
                            // Require both sides to be reasonably long before allowing a substring match —
                            // short names (e.g. "Goo") otherwise false-match as substrings of unrelated titles.
                            val ln = normalize(it.name)
                            val rn = normalize(lfmName)
                            minOf(ln.length, rn.length) >= 6 && (ln.contains(rn) || rn.contains(ln))
                        }
                    }
                }.awaitAll().filterNotNull()
            }.distinctBy { it.id }.take(config.size)
            DesktopSectionItems.Albums(matched, scrobblesMap)
        }
        SectionContentType.ARTISTS -> {
            val topArtists = lfm.getTopArtists(username, period, config.size)
            val allLocalArtists = client.getArtists()
            fun normalize(name: String) = name.lowercase().removePrefix("the ").trim()
            val scrobblesMap = topArtists.associate { normalize(it.name) to it.playCountInt.toLong() }
            val matched = topArtists.mapNotNull { lfmArtist ->
                val norm = normalize(lfmArtist.name)
                allLocalArtists.firstOrNull { normalize(it.name) == norm }
            }
            DesktopSectionItems.Artists(matched, scrobblesMap)
        }
        SectionContentType.TRACKS -> {
            val topTracks = lfm.getTopTracks(username, period, config.size)
            val scrobblesMap = topTracks.associate {
                "${it.artist.name.lowercase()}::${it.name.lowercase()}" to it.playCountLong
            }
            val matched = coroutineScope {
                topTracks.map { lfmTrack ->
                    async {
                        val results = client.search(lfmTrack.name).song
                        results.firstOrNull {
                            it.title.equals(lfmTrack.name, ignoreCase = true) &&
                                it.artist?.equals(lfmTrack.artist.name, ignoreCase = true) == true
                        } ?: results.firstOrNull { it.title.equals(lfmTrack.name, ignoreCase = true) }
                    }
                }.awaitAll().filterNotNull()
            }
            DesktopSectionItems.Tracks(matched, scrobblesMap)
        }
        else -> DesktopSectionItems.Empty
    }
}

// ── Section block ─────────────────────────────────────────────────────────────

@Composable
private fun SectionBlock(section: DesktopSection, client: SubsonicClient?, onAlbumClick: (AlbumDto) -> Unit, onArtistClick: (ArtistIndexEntry) -> Unit = {}) {
    Column(modifier = Modifier.padding(bottom = 28.dp)) {
        Text(
            section.config.title,
            color = LocalNeiroPalette.current.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 28.dp, bottom = 12.dp)
        )
        when (val items = section.items) {
            is DesktopSectionItems.Albums -> {
                val itemSize = when (section.config.itemSize) {
                    ItemSize.SMALL  -> 130.dp
                    ItemSize.LARGE  -> 220.dp
                    else            -> 170.dp
                }
                when (section.config.layout) {
                    SectionLayout.GRID  -> AlbumGrid(items.items, itemSize, client, items.scrobbles, onClick = onAlbumClick)
                    SectionLayout.LIST  -> AlbumList(items.items, client, items.scrobbles, onClick = onAlbumClick)
                    else                -> AlbumShelf(items.items, itemSize, section.config.itemShape, client, items.scrobbles, onClick = onAlbumClick)
                }
            }
            is DesktopSectionItems.Artists ->
                ArtistShelf(items.items, client, items.scrobbles, onArtistClick)
            is DesktopSectionItems.Playlists -> {
                val scope = rememberCoroutineScope()
                PlaylistShelf(items.items, client) { pl ->
                    scope.launch {
                        client?.getPlaylist(pl.id)?.entry?.let { AppState.player.playQueue(it) }
                    }
                }
            }
            is DesktopSectionItems.Tracks ->
                TrackList(items.items, client, items.scrobbles) { song ->
                    AppState.player.playQueue(listOf(song))
                }
            is DesktopSectionItems.Podcasts ->
                PodcastEpisodeShelf(items.items) { episode, sub ->
                    AppState.player.playUrl(episode.audioUrl, episode.title, artist = sub.title)
                }
            else -> Unit
        }
    }
}

// ── Mouse-wheel horizontal scrolling ────────────────────────────────────────
// LazyRow doesn't scroll on a plain vertical mouse-wheel by default on desktop —
// redirect wheel deltas (or trackpad horizontal deltas) into the list's scroll.
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private fun Modifier.horizontalWheelScroll(state: LazyListState, scope: CoroutineScope): Modifier =
    onPointerEvent(PointerEventType.Scroll) { event ->
        val change = event.changes.first()
        val delta = change.scrollDelta
        val amount = if (delta.x != 0f) delta.x else delta.y
        if (amount != 0f) {
            scope.launch { state.scrollBy(amount * 60f) }
            change.consume()
        }
    }

// ── Album shelf ───────────────────────────────────────────────────────────────

@Composable
private fun AlbumShelf(
    albums: List<AlbumDto>,
    itemSize: Dp,
    shape: ItemShape,
    client: SubsonicClient?,
    scrobbles: Map<String, Long> = emptyMap(),
    onClick: (AlbumDto) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LazyRow(
        state = listState,
        modifier = Modifier.horizontalWheelScroll(listState, scope),
        contentPadding = PaddingValues(horizontal = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(albums, key = { it.id }) { album ->
            AlbumCard(album, itemSize, shape, client, scrobbles[album.name.lowercase()] ?: 0L, onClick)
        }
    }
}

@Composable
private fun AlbumGrid(
    albums: List<AlbumDto>,
    itemSize: Dp,
    client: SubsonicClient?,
    scrobbles: Map<String, Long> = emptyMap(),
    onClick: (AlbumDto) -> Unit
) {
    val rows = albums.chunked(4)
    Column(modifier = Modifier.padding(horizontal = 28.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { album ->
                    AlbumCard(album, itemSize, ItemShape.ROUNDED, client, scrobbles[album.name.lowercase()] ?: 0L, onClick)
                }
                repeat(4 - row.size) { Spacer(Modifier.width(itemSize)) }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun AlbumList(
    albums: List<AlbumDto>,
    client: SubsonicClient?,
    scrobbles: Map<String, Long> = emptyMap(),
    onClick: (AlbumDto) -> Unit
) {
    val palette = LocalNeiroPalette.current
    val twoCol = albums.size > 6
    val columns = if (twoCol) 2 else 1
    val perCol = if (twoCol) (albums.size + 1) / 2 else albums.size

    Row(modifier = Modifier.padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(columns) { col ->
            val slice = albums.drop(col * perCol).take(perCol)
            Column(modifier = Modifier.weight(1f)) {
                slice.forEachIndexed { index, album ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onClick(album) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = album.coverArt?.let { client?.coverArtUrl(it, size = 96) },
                            contentDescription = album.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(NeiroSurfaceHigh)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(album.name, color = palette.textPrimary, fontSize = 14.sp,
                                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sub = scrobbles[album.name.lowercase()]
                                ?.let { fmtCount(it) + " scrobbles" }
                                ?: listOfNotNull(album.artist, album.year?.toString()).joinToString(" · ")
                            Text(sub, color = palette.textSecondary, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (index < slice.lastIndex) {
                        HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.08f), thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 60.dp))
                    }
                }
            }
        }
    }
}

// ── Track list (Last.fm Top Tracks) ─────────────────────────────────────────────

@Composable
private fun TrackList(
    songs: List<dev.neiro.desktop.data.api.SongDto>,
    client: SubsonicClient?,
    scrobbles: Map<String, Long> = emptyMap(),
    onClick: (dev.neiro.desktop.data.api.SongDto) -> Unit
) {
    val palette = LocalNeiroPalette.current
    val twoCol = songs.size > 6
    val columns = if (twoCol) 2 else 1
    val perCol = if (twoCol) (songs.size + 1) / 2 else songs.size

    Row(modifier = Modifier.padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(columns) { col ->
            val slice = songs.drop(col * perCol).take(perCol)
            Column(modifier = Modifier.weight(1f)) {
                slice.forEachIndexed { index, song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onClick(song) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = song.coverArt?.let { client?.coverArtUrl(it, size = 96) },
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(NeiroSurfaceHigh)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(song.title, color = palette.textPrimary, fontSize = 14.sp,
                                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val key = "${(song.artist ?: "").lowercase()}::${song.title.lowercase()}"
                            val sub = scrobbles[key]
                                ?.let { fmtCount(it) + " scrobbles" }
                                ?: (song.artist ?: "")
                            Text(sub, color = palette.textSecondary, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (index < slice.lastIndex) {
                        HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.08f), thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 60.dp))
                    }
                }
            }
        }
    }
}

// ── Podcast episode shelf ────────────────────────────────────────────────────

@Composable
private fun PodcastEpisodeShelf(
    items: List<Pair<dev.neiro.desktop.data.podcast.PodcastEpisode, dev.neiro.desktop.data.podcast.PodcastSubscription>>,
    onClick: (dev.neiro.desktop.data.podcast.PodcastEpisode, dev.neiro.desktop.data.podcast.PodcastSubscription) -> Unit
) {
    val palette = LocalNeiroPalette.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LazyRow(
        state = listState,
        modifier = Modifier.horizontalWheelScroll(listState, scope),
        contentPadding = PaddingValues(horizontal = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(items, key = { it.first.guid }) { (episode, sub) ->
            Column(
                modifier = Modifier.width(170.dp).clickable { onClick(episode, sub) }
            ) {
                AsyncImage(
                    model = episode.imageUrl ?: sub.imageUrl,
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(170.dp).clip(RoundedCornerShape(10.dp)).background(NeiroSurfaceHigh)
                )
                Spacer(Modifier.height(6.dp))
                Text(episode.title, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(sub.title, color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun AlbumCard(
    album: AlbumDto,
    size: Dp,
    shape: ItemShape,
    client: SubsonicClient?,
    scrobbles: Long = 0L,
    onClick: (AlbumDto) -> Unit
) {
    val palette = LocalNeiroPalette.current
    val clipShape = when (shape) {
        ItemShape.CIRCLE  -> CircleShape
        ItemShape.ROUNDED -> RoundedCornerShape(10.dp)
        else              -> RoundedCornerShape(6.dp)
    }
    Column(modifier = Modifier.width(size).clickable { onClick(album) }) {
        AsyncImage(
            model = album.coverArt?.let { client?.coverArtUrl(it) },
            contentDescription = album.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(clipShape).background(NeiroSurfaceHigh)
        )
        Spacer(Modifier.height(6.dp))
        Text(album.name, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (scrobbles > 0) {
            Text(
                fmtCount(scrobbles) + " scrobbles",
                color = palette.accent,
                fontSize = 11.sp,
                maxLines = 1
            )
        } else {
            Text(album.artist ?: "", color = palette.textSecondary, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun fmtCount(n: Long) = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000.0)
    n >= 1_000     -> "%.1fK".format(n / 1_000.0)
    else           -> n.toString()
}

// ── Artist shelf ──────────────────────────────────────────────────────────────

@Composable
private fun ArtistShelf(artists: List<ArtistIndexEntry>, client: SubsonicClient?, scrobbles: Map<String, Long> = emptyMap(), onClick: (ArtistIndexEntry) -> Unit = {}) {
    val palette = LocalNeiroPalette.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LazyRow(
        state = listState,
        modifier = Modifier.horizontalWheelScroll(listState, scope),
        contentPadding = PaddingValues(horizontal = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(artists, key = { it.id }) { artist ->
            val plays = scrobbles[artist.name.lowercase().removePrefix("the ").trim()]
            Column(
                modifier = Modifier.width(110.dp).clickable { onClick(artist) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AsyncImage(
                    model = artist.coverArt?.let { client?.coverArtUrl(it) },
                    contentDescription = artist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(110.dp).clip(CircleShape).background(NeiroSurfaceHigh)
                )
                Spacer(Modifier.height(6.dp))
                Text(artist.name, color = palette.textPrimary, fontSize = 12.sp,
                    fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (plays != null) {
                    Text("${fmtCount(plays)} Scrobbles", color = palette.textSecondary, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}

// ── Playlist shelf ────────────────────────────────────────────────────────────

@Composable
private fun PlaylistShelf(
    playlists: List<PlaylistDto>,
    client: SubsonicClient?,
    onClick: (PlaylistDto) -> Unit
) {
    val palette = LocalNeiroPalette.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LazyRow(
        state = listState,
        modifier = Modifier.horizontalWheelScroll(listState, scope),
        contentPadding = PaddingValues(horizontal = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(playlists, key = { it.id }) { pl ->
            Column(modifier = Modifier.width(150.dp).clickable { onClick(pl) }) {
                AsyncImage(
                    model = pl.coverArt?.let { client?.coverArtUrl(it) },
                    contentDescription = pl.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(150.dp).clip(RoundedCornerShape(10.dp)).background(NeiroSurfaceHigh)
                )
                Spacer(Modifier.height(6.dp))
                Text(pl.name, color = palette.textPrimary, fontSize = 13.sp,
                    fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${pl.songCount} songs", color = palette.textSecondary, fontSize = 12.sp)
            }
        }
    }
}

// ── Shimmer placeholder ───────────────────────────────────────────────────────

@Composable
private fun ShimmerSection(title: String, layout: SectionLayout) {
    val palette = LocalNeiroPalette.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shimmerX by transition.animateFloat(
        initialValue = -600f, targetValue = 1400f, label = "shimmerX",
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart)
    )
    val brush = Brush.linearGradient(
        colors = listOf(NeiroSurfaceHigh, palette.surface.copy(alpha = 0.7f), NeiroSurfaceHigh),
        start = Offset(shimmerX, 0f), end = Offset(shimmerX + 400f, 200f)
    )

    Column(modifier = Modifier.padding(bottom = 28.dp)) {
        Text(title, color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 28.dp, bottom = 12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(6) {
                Column(modifier = Modifier.width(170.dp)) {
                    Box(Modifier.size(170.dp).clip(RoundedCornerShape(10.dp)).background(brush))
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth(0.8f).height(13.dp).clip(RoundedCornerShape(4.dp)).background(brush))
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth(0.5f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(brush))
                }
            }
        }
    }
}
