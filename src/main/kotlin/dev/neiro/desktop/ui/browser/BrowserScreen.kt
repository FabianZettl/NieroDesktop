package dev.neiro.desktop.ui.browser

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.input.key.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.AlbumDto
import dev.neiro.desktop.data.api.ArtistIndexEntry
import dev.neiro.desktop.data.api.SongDto
import dev.neiro.desktop.data.api.SubsonicClient
import dev.neiro.desktop.ui.theme.LocalNeiroDarkMode
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroDivider
import dev.neiro.desktop.ui.theme.NeiroDividerLight
import dev.neiro.desktop.ui.theme.NeiroSurfaceHigh
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BrowserScreen(
    onAlbumClick: (AlbumDto) -> Unit = {}
) {
    val palette  = LocalNeiroPalette.current
    val isDark   = LocalNeiroDarkMode.current
    val client   by AppState.client.collectAsState()
    val scope    = rememberCoroutineScope()

    var artists        by remember { mutableStateOf<List<ArtistIndexEntry>>(emptyList()) }
    var selectedArtist by remember { mutableStateOf<ArtistIndexEntry?>(null) }
    var artistAlbums   by remember { mutableStateOf<List<AlbumDto>>(emptyList()) }
    var expandedAlbum  by remember { mutableStateOf<AlbumDto?>(null) }
    var expandedSongs  by remember { mutableStateOf<List<SongDto>>(emptyList()) }
    var loadingAlbums  by remember { mutableStateOf(false) }

    // Typeahead state
    var typeahead      by remember { mutableStateOf("") }
    var typeaheadJob   by remember { mutableStateOf<Job?>(null) }
    val focusRequester = remember { FocusRequester() }

    // Load artist list once
    LaunchedEffect(client) {
        artists = client?.getArtists() ?: emptyList()
        if (selectedArtist == null) selectedArtist = artists.firstOrNull()
    }

    // Load albums when artist changes
    LaunchedEffect(selectedArtist) {
        val a = selectedArtist ?: return@LaunchedEffect
        loadingAlbums = true
        expandedAlbum = null
        expandedSongs = emptyList()
        artistAlbums = client?.getArtist(a.id)?.album?.sortedBy { it.year ?: 9999 } ?: emptyList()
        loadingAlbums = false
    }

    val dividerColor = if (isDark) NeiroDivider else NeiroDividerLight

    Row(Modifier.fillMaxSize()) {

        // ── Left: Artist list ──────────────────────────────────────────────
        val artistListState = rememberLazyListState()

        LaunchedEffect(Unit) { focusRequester.requestFocus() }

        LazyColumn(
            state = artistListState,
            modifier = Modifier
                .width(220.dp)
                .fillMaxHeight()
                .background(if (isDark) palette.surface else Color(0xFFF5F5F7))
                .focusRequester(focusRequester)
                .focusTarget()
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val ch = event.utf16CodePoint.toChar()
                    if (!ch.isLetter()) return@onKeyEvent false
                    typeahead += ch.lowercaseChar()
                    typeaheadJob?.cancel()
                    typeaheadJob = scope.launch {
                        delay(800)
                        typeahead = ""
                    }
                    val idx = artists.indexOfFirst { it.name.lowercase().startsWith(typeahead) }
                    if (idx >= 0) {
                        selectedArtist = artists[idx]
                        scope.launch { artistListState.animateScrollToItem(idx) }
                    }
                    true
                }
        ) {
            items(artists, key = { it.id }) { artist ->
                val selected = artist.id == selectedArtist?.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (selected) palette.accent.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { selectedArtist = artist }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = artist.coverArt?.let { client?.coverArtUrl(it, size = 72) },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(NeiroSurfaceHigh)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            artist.name,
                            color = if (selected) palette.accent else palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${artist.albumCount} Alben",
                            color = palette.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        VerticalDivider(color = dividerColor.copy(alpha = 0.5f), thickness = 0.5.dp)

        // ── Right: Albums grouped by year ──────────────────────────────────
        val byYear = remember(artistAlbums) { artistAlbums.groupBy { it.year ?: 0 }.toSortedMap() }

        if (loadingAlbums) {
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxHeight().background(palette.background),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                byYear.forEach { (year, albums) ->
                    item(key = "year_$year") {
                        YearSection(
                            year = year,
                            albums = albums,
                            expandedAlbum = expandedAlbum,
                            expandedSongs = expandedSongs,
                            client = client,
                            palette = palette,
                            onAlbumToggle = { album ->
                                if (expandedAlbum?.id == album.id) {
                                    expandedAlbum = null
                                    expandedSongs = emptyList()
                                } else {
                                    expandedAlbum = album
                                    expandedSongs = emptyList()
                                    scope.launch {
                                        expandedSongs = client?.getAlbum(album.id)?.song ?: emptyList()
                                    }
                                }
                            },
                            onClose = {
                                expandedAlbum = null
                                expandedSongs = emptyList()
                            },
                            onPlayAll = { songs ->
                                AppState.player.playQueue(songs)
                            }
                        )
                    }
                }
            }
        }
    }
}

// ── Year section ──────────────────────────────────────────────────────────────

@Composable
private fun YearSection(
    year: Int,
    albums: List<AlbumDto>,
    expandedAlbum: AlbumDto?,
    expandedSongs: List<SongDto>,
    client: SubsonicClient?,
    palette: dev.neiro.desktop.ui.theme.NeiroPalette,
    onAlbumToggle: (AlbumDto) -> Unit,
    onClose: () -> Unit,
    onPlayAll: (List<SongDto>) -> Unit
) {
    Column {
        // Year header
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (year == 0) "Unbekannt" else year.toString(),
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(end = 12.dp)
            )
            HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.2f), thickness = 0.5.dp, modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(14.dp))

        // Album covers row
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            albums.forEach { album ->
                val isExpanded = expandedAlbum?.id == album.id
                AlbumCoverItem(
                    album = album,
                    isExpanded = isExpanded,
                    client = client,
                    palette = palette,
                    onClick = { onAlbumToggle(album) }
                )
            }
        }

        // Expanded tracklist card — shown when any album in this year is expanded
        val expanded = albums.find { it.id == expandedAlbum?.id }
        AnimatedVisibility(
            visible = expanded != null,
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit  = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
        ) {
            if (expanded != null) {
                Spacer(Modifier.height(14.dp))
                ExpandedAlbumCard(
                    album = expanded,
                    songs = expandedSongs,
                    client = client,
                    palette = palette,
                    onClose = onClose,
                    onPlayAll = { onPlayAll(expandedSongs) }
                )
            }
        }
    }
}

// ── Album cover thumbnail ─────────────────────────────────────────────────────

@Composable
private fun AlbumCoverItem(
    album: AlbumDto,
    isExpanded: Boolean,
    client: SubsonicClient?,
    palette: dev.neiro.desktop.ui.theme.NeiroPalette,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        if (isExpanded) palette.accent else Color.Transparent,
        label = "border"
    )
    Column(
        modifier = Modifier.width(150.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.Start
    ) {
        Box {
            AsyncImage(
                model = album.coverArt?.let { client?.coverArtUrl(it) },
                contentDescription = album.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(150.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(NeiroSurfaceHigh)
            )
            if (isExpanded) {
                Box(
                    Modifier
                        .size(150.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.accent.copy(alpha = 0.15f))
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(album.name, color = palette.textPrimary, fontSize = 13.sp,
            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album.artist ?: "", color = palette.textSecondary, fontSize = 12.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ── Expanded tracklist card ───────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpandedAlbumCard(
    album: AlbumDto,
    songs: List<SongDto>,
    client: SubsonicClient?,
    palette: dev.neiro.desktop.ui.theme.NeiroPalette,
    onClose: () -> Unit,
    onPlayAll: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
    ) {
        // Washed-out album art as background
        AsyncImage(
            model = album.coverArt?.let { client?.coverArtUrl(it, size = 800) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.45f,
            modifier = Modifier.matchParentSize()
        )
        // Dark overlay
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.55f)))

        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.Top
        ) {
            // ── Left: cover + info + play button ──────────────────────────
            Column(Modifier.width(180.dp)) {
                AsyncImage(
                    model = album.coverArt?.let { client?.coverArtUrl(it) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(160.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(NeiroSurfaceHigh)
                )
                Spacer(Modifier.height(12.dp))
                Text(album.name, color = Color.White, fontSize = 15.sp,
                    fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(album.artist, album.year?.toString()).joinToString(" · "),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onPlayAll,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Abspielen", fontSize = 12.sp)
                }
            }

            Spacer(Modifier.width(20.dp))

            // ── Right: tracklist ──────────────────────────────────────────
            if (songs.isEmpty()) {
                Box(Modifier.weight(1f).height(160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            } else {
                Column(Modifier.weight(1f)) {
                    songs.forEachIndexed { index, song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(onDoubleClick = { AppState.player.playQueue(songs, index) }) {}
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${index + 1}",
                                color = Color.White.copy(alpha = 0.4f),
                                fontSize = 12.sp,
                                modifier = Modifier.width(24.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                song.title,
                                color = Color.White,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "%d:%02d".format(song.duration / 60, song.duration % 60),
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 12.sp
                            )
                        }
                        if (index < songs.lastIndex) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.07f),
                                thickness = 0.5.dp
                            )
                        }
                    }
                }
            }
        }

        // Close button
        IconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(28.dp)
        ) {
            Icon(Icons.Default.Close, "Schließen", tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp))
        }
    }
}

