package dev.neiro.desktop.ui.artist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.AlbumDto
import dev.neiro.desktop.data.api.ArtistWithAlbums
import dev.neiro.desktop.data.api.LastFmClient
import dev.neiro.desktop.data.api.LfmTrack
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroPalette
import dev.neiro.desktop.ui.theme.NieroSurfaceHigh
import dev.neiro.desktop.ui.theme.extractPalette
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.net.URLEncoder

@Composable
fun ArtistScreen(
    artistId: String,
    onAlbumClick: (AlbumDto) -> Unit,
    onBack: () -> Unit
) {
    val client by AppState.client.collectAsState()
    val prefs by DesktopPreferences.prefs.collectAsState()
    val scope = rememberCoroutineScope()

    var artist by remember { mutableStateOf<ArtistWithAlbums?>(null) }
    var artistInfo by remember { mutableStateOf<LastFmClient.LfmArtistInfo?>(null) }
    var topTracks by remember { mutableStateOf<List<LfmTrack>>(emptyList()) }
    // trackName.lowercase() -> user play count; loaded after topTracks arrive
    var userTrackPlays by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var localPalette by remember { mutableStateOf(NeiroPalette()) }

    LaunchedEffect(artistId) {
        loading = true
        artist = client?.getArtist(artistId)
        loading = false

        val name = artist?.name ?: return@LaunchedEffect
        val lfm = LastFmClient()
        launch { artistInfo = lfm.getArtistInfo(name, prefs.lastFmUsername) }
        launch { topTracks = lfm.getArtistTopTracks(name, 10) }
    }

    // Once top tracks are loaded, fetch per-user play counts in parallel
    LaunchedEffect(topTracks, prefs.lastFmUsername) {
        if (topTracks.isEmpty() || prefs.lastFmUsername.isBlank()) return@LaunchedEffect
        val artistName = artist?.name ?: return@LaunchedEffect
        val lfm = LastFmClient()
        userTrackPlays = coroutineScope {
            topTracks.map { track ->
                async { track.name.lowercase() to lfm.getUserPlayCountForTrack(track.name, artistName, prefs.lastFmUsername) }
            }.map { it.await() }.toMap()
        }
    }

    LaunchedEffect(artistInfo, artist) {
        val imageUrl = artistInfo?.imageUrl?.takeIf { it.isNotBlank() }
            ?: artist?.album?.firstOrNull()?.coverArt?.let { client?.coverArtUrl(it) }
        localPalette = extractPalette(imageUrl)
        AppState.viewingPalette.value = localPalette
    }
    DisposableEffect(Unit) {
        onDispose { AppState.viewingPalette.value = null }
    }

    val palette = LocalNeiroPalette.current

    Box(Modifier.fillMaxSize().background(palette.background)) {
            when {
                loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
                artist != null -> {
                    val a = artist!!
                    val albums = a.album ?: emptyList()
                    val tags = artistInfo?.tags?.tag?.map { it.name }?.take(6)
                        ?.takeIf { it.isNotEmpty() }
                        ?: albums.flatMap { it.allGenres() }.distinct().take(6)

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {

                        // ── Header ───────────────────────────────────────────
                        item {
                            ArtistHeader(
                                name = a.name,
                                imageUrl = artistInfo?.imageUrl?.takeIf { it.isNotBlank() }
                                    ?: albums.firstOrNull()?.coverArt?.let { client?.coverArtUrl(it) },
                                palette = palette
                            )
                        }

                        // ── Genre tags ───────────────────────────────────────
                        if (tags.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    tags.forEach { tag ->
                                        SuggestionChip(onClick = {}, label = { Text(tag, fontSize = 12.sp) })
                                    }
                                }
                            }
                        }

                        // ── Last.fm stats ────────────────────────────────────
                        artistInfo?.let { info ->
                            val userPlays = info.stats.userplaycount.toLongOrNull() ?: 0L
                            val listeners = info.stats.listeners.toLongOrNull() ?: 0L
                            val globalPlays = info.stats.playcount.toLongOrNull() ?: 0L
                            if (userPlays > 0 || listeners > 0 || globalPlays > 0) {
                                item {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(32.dp)
                                    ) {
                                        if (userPlays > 0) StatPill(formatCount(userPlays), "Your scrobbles", palette.accent)
                                        if (listeners > 0) StatPill(formatCount(listeners), "Listeners", palette.textPrimary)
                                        if (globalPlays > 0) StatPill(formatCount(globalPlays), "Scrobbles", palette.textPrimary)
                                    }
                                }
                            }
                        }

                        // ── Biography ────────────────────────────────────────
                        artistInfo?.biography?.takeIf { it.isNotBlank() }?.let { bio ->
                            item { BiographySection(bio, palette) }
                        }

                        // ── External links ───────────────────────────────────
                        item {
                            val encoded = URLEncoder.encode(a.name, "UTF-8")
                            val links = listOf(
                                "Last.fm" to (artistInfo?.url?.takeIf { it.isNotBlank() }
                                    ?: "https://www.last.fm/music/$encoded"),
                                "Wikipedia" to "https://en.wikipedia.org/wiki/Special:Search?search=$encoded",
                                "RateYourMusic" to "https://rateyourmusic.com/search?searchterm=$encoded&searchtype=a"
                            )
                            Row(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                links.forEach { (label, url) ->
                                    OutlinedButton(onClick = {
                                        runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) }
                                    }) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(label, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        // ── Top Tracks ───────────────────────────────────────
                        if (topTracks.isNotEmpty()) {
                            item {
                                Text("Top Tracks", color = palette.textPrimary, fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 8.dp))
                            }
                            item {
                                val rows = topTracks.chunked(2)
                                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                                    rows.forEach { row ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            row.forEach { track ->
                                                TopTrackCell(
                                                    rank = topTracks.indexOf(track) + 1,
                                                    track = track,
                                                    userPlays = userTrackPlays[track.name.lowercase()],
                                                    palette = palette,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    scope.launch {
                                                        val songs = client?.search(track.name)?.song ?: return@launch
                                                        val best = songs.firstOrNull { it.title.equals(track.name, true) } ?: songs.firstOrNull() ?: return@launch
                                                        AppState.player.playQueue(listOf(best))
                                                    }
                                                }
                                            }
                                            if (row.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        // ── Albums ───────────────────────────────────────────
                        item {
                            Text("${albums.size} Album${if (albums.size != 1) "s" else ""}",
                                color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 24.dp, top = 20.dp, bottom = 8.dp))
                        }
                        val albumRows = albums.chunked(3)
                        items(albumRows) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                row.forEach { album ->
                                    Column(modifier = Modifier.weight(1f).clickable { onAlbumClick(album) }) {
                                        val coverUrl = album.coverArt?.let { client?.coverArtUrl(it) }
                                        AsyncImage(
                                            model = coverUrl, contentDescription = album.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                                .clip(RoundedCornerShape(8.dp)).background(NieroSurfaceHigh)
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(album.name, color = palette.textPrimary, fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            album.year?.let { Text("$it", color = palette.textSecondary, fontSize = 12.sp) }
                                            album.allGenres().firstOrNull()?.let {
                                                Text(it, color = palette.accent, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
}

@Composable
private fun ArtistHeader(name: String, imageUrl: String?, palette: NeiroPalette) {
    Box(modifier = Modifier.fillMaxWidth().height(320.dp)) {
        if (imageUrl != null) {
            AsyncImage(model = imageUrl, contentDescription = name, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(palette.accent.copy(alpha = 0.6f), palette.background))))
        }
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                colorStops = arrayOf(0f to Color.Transparent, 0.5f to Color.Black.copy(0.2f), 1f to Color.Black.copy(0.8f))
            )))
        Text(name, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomStart).padding(24.dp))
    }
}

@Composable
private fun StatPill(value: String, label: String, valueColor: androidx.compose.ui.graphics.Color) {
    val palette = LocalNeiroPalette.current
    Column {
        Text(value, color = valueColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = palette.textSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun BiographySection(bio: String, palette: NeiroPalette) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text("About", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(bio, color = palette.textSecondary, fontSize = 13.sp,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = if (expanded) TextOverflow.Visible else TextOverflow.Ellipsis)
        TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Show less" else "Read more", color = palette.accent, fontSize = 12.sp)
        }
    }
}

@Composable
private fun TopTrackCell(
    rank: Int,
    track: LfmTrack,
    userPlays: Long?,          // null = still loading, 0 = not played
    palette: NeiroPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("$rank", color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            Text(track.name, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            when {
                userPlays == null -> Text("Loading…", color = palette.textSecondary, fontSize = 11.sp)
                userPlays > 0    -> Text("${formatCount(userPlays)} scrobbles", color = palette.accent, fontSize = 11.sp)
                else             -> Text("${formatCount(track.playCountLong)} global plays", color = palette.textSecondary, fontSize = 11.sp)
            }
        }
        Icon(Icons.Default.PlayArrow, null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
    }
}

fun formatCount(n: Long) = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000.0)
    n >= 1_000     -> "%.1fK".format(n / 1_000.0)
    else           -> n.toString()
}
