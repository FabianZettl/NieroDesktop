package dev.neiro.desktop.ui.album

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.AlbumDto
import dev.neiro.desktop.data.api.LastFmClient
import dev.neiro.desktop.data.api.SongDto
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroSurfaceHigh
import dev.neiro.desktop.ui.theme.NeiroDivider
import dev.neiro.desktop.ui.theme.extractPalette
import dev.neiro.desktop.ui.theme.NeiroPalette
import kotlinx.coroutines.launch

@Composable
fun AlbumScreen(
    albumId: String,
    onArtistClick: (artistId: String, artistName: String) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    val client by AppState.client.collectAsState()
    val prefs by DesktopPreferences.prefs.collectAsState()
    val scope = rememberCoroutineScope()
    val playerState by AppState.player.state.collectAsState()

    var album by remember { mutableStateOf<AlbumDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var localPalette by remember { mutableStateOf(NeiroPalette()) }
    var albumScrobbles by remember { mutableStateOf(0L) }

    LaunchedEffect(albumId) {
        loading = true
        album = client?.getAlbum(albumId)
        loading = false
    }

    LaunchedEffect(album?.name, prefs.lastFmUsername) {
        val a = album ?: return@LaunchedEffect
        if (prefs.lastFmUsername.isBlank()) return@LaunchedEffect
        val lfmInfo = LastFmClient().getAlbumInfo(a.name, a.artist ?: "", prefs.lastFmUsername)
        albumScrobbles = lfmInfo?.userplaycount?.toLongOrNull() ?: 0L
    }

    // Extract palette from this album's cover and push it globally
    LaunchedEffect(album?.coverArt) {
        val url = album?.coverArt?.let { client?.coverArtUrl(it) }
        localPalette = extractPalette(url)
        AppState.viewingPalette.value = localPalette
    }
    DisposableEffect(Unit) {
        onDispose { AppState.viewingPalette.value = null }
    }

    val palette = LocalNeiroPalette.current

    Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
                album != null -> {
                    val a = album!!
                    val coverUrl = a.coverArt?.let { client?.coverArtUrl(it, 400) }
                    val isPlayingThisAlbum = a.song.any { it.id == playerState.currentSong?.id }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        // ── Header ─────────────────────────────────────────────
                        item {
                            Box(modifier = Modifier.fillMaxWidth().height(320.dp)) {
                                // Blurred background from cover
                                AsyncImage(
                                    model = coverUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                // Gradient overlay
                                Box(
                                    modifier = Modifier.fillMaxSize().background(
                                        Brush.verticalGradient(
                                            listOf(
                                                palette.background.copy(alpha = 0.3f),
                                                palette.background.copy(alpha = 0.85f),
                                                palette.background
                                            )
                                        )
                                    )
                                )
                                // Content
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(24.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    AsyncImage(
                                        model = coverUrl,
                                        contentDescription = a.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(140.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(NeiroSurfaceHigh)
                                    )
                                    Spacer(Modifier.width(20.dp))
                                    Column {
                                        Text(
                                            a.name,
                                            color = palette.textPrimary,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            a.artist ?: "",
                                            color = palette.accent,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.clickable(enabled = !a.artistId.isNullOrBlank()) {
                                                onArtistClick(a.artistId ?: "", a.artist ?: "")
                                            }
                                        )
                                        val metaParts = buildList {
                                            a.year?.let { add("$it") }
                                            add("${a.songCount} songs")
                                            if (albumScrobbles > 0) add("$albumScrobbles scrobbles")
                                        }
                                        Text(
                                            metaParts.joinToString("  ·  "),
                                            color = palette.textSecondary,
                                            fontSize = 13.sp
                                        )
                                        Spacer(Modifier.height(16.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Button(
                                                onClick = {
                                                    scope.launch { AppState.player.playQueue(a.song, 0) }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                                            ) {
                                                Icon(
                                                    if (isPlayingThisAlbum && playerState.isPlaying)
                                                        Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    null, modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(if (isPlayingThisAlbum && playerState.isPlaying) "Pause" else "Play")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    scope.launch { AppState.player.playQueue(a.song.shuffled(), 0) }
                                                },
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary)
                                            ) {
                                                Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Shuffle")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ── Track list ──────────────────────────────────────────
                        itemsIndexed(a.song) { index, song ->
                            TrackRow(
                                index = index + 1,
                                song = song,
                                isPlaying = song.id == playerState.currentSong?.id && playerState.isPlaying,
                                palette = palette
                            ) {
                                scope.launch { AppState.player.playQueue(a.song, index) }
                            }
                            if (index < a.song.lastIndex) {
                                HorizontalDivider(
                                    color = NeiroDivider,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
}

@Composable
private fun TrackRow(
    index: Int,
    song: SongDto,
    isPlaying: Boolean,
    palette: dev.neiro.desktop.ui.theme.NeiroPalette,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (isPlaying) palette.accent.copy(alpha = 0.08f) else androidx.compose.ui.graphics.Color.Transparent)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Track number / playing indicator
        Box(modifier = Modifier.width(32.dp), contentAlignment = Alignment.Center) {
            if (isPlaying) {
                Icon(Icons.Default.PlayArrow, null, tint = palette.accent, modifier = Modifier.size(18.dp))
            } else {
                Text(
                    "$index",
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                song.title,
                color = if (isPlaying) palette.accent else palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!song.artist.isNullOrBlank() && song.artist != song.album) {
                Text(song.artist, color = palette.textSecondary, fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        var isStarred by remember(song.id) { mutableStateOf(song.starred != null) }
        var showAddToPlaylist by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        IconButton(
            onClick = {
                scope.launch {
                    isStarred = dev.neiro.desktop.data.FavoritesManager.toggleTrackFavorite(song, isStarred)
                }
            },
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                if (isStarred) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Favorit",
                tint = if (isStarred) palette.accent else palette.textSecondary.copy(alpha = 0.5f),
                modifier = Modifier.size(15.dp)
            )
        }
        IconButton(onClick = { showAddToPlaylist = true }, modifier = Modifier.size(28.dp)) {
            Icon(
                Icons.Default.PlaylistAdd,
                contentDescription = "Zu Playlist hinzufügen",
                tint = palette.textSecondary.copy(alpha = 0.5f),
                modifier = Modifier.size(17.dp)
            )
        }
        if (showAddToPlaylist) {
            dev.neiro.desktop.ui.components.AddToPlaylistDialog(
                songIds = listOf(song.id),
                onDismiss = { showAddToPlaylist = false }
            )
        }
        Spacer(Modifier.width(4.dp))
        val dur = song.duration
        if (dur > 0) {
            Text(
                "%d:%02d".format(dur / 60, dur % 60),
                color = palette.textSecondary,
                fontSize = 13.sp
            )
        }
    }
}
