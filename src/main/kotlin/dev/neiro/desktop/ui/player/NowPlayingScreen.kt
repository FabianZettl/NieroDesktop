package dev.neiro.desktop.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import androidx.compose.foundation.lazy.rememberLazyListState
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.LastFmClient
import dev.neiro.desktop.data.api.StructuredLyrics
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.ui.NavigationState
import dev.neiro.desktop.ui.Screen
import dev.neiro.desktop.ui.theme.LocalNeiroDarkMode
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroSurfaceHigh
import kotlinx.coroutines.launch

@Composable
fun NowPlayingScreen(onBack: () -> Unit) {
    val palette     = LocalNeiroPalette.current
    val isDark      = LocalNeiroDarkMode.current
    val playerState by AppState.player.state.collectAsState()
    val client      by AppState.client.collectAsState()
    val prefs       by DesktopPreferences.prefs.collectAsState()
    val scope       = rememberCoroutineScope()

    val song     = playerState.currentSong
    val coverUrl = song?.coverArt?.let { client?.coverArtUrl(it) }

    var isLoved    by remember(song?.id) { mutableStateOf(false) }
    var showQueue  by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var lyrics     by remember(song?.id) { mutableStateOf<StructuredLyrics?>(null) }

    LaunchedEffect(song?.id) {
        lyrics = null
        showLyrics = false
        val id = song?.id ?: return@LaunchedEffect
        val c  = client  ?: return@LaunchedEffect
        lyrics = c.getLyrics(id)
    }

    val canLove = prefs.lastFmSessionKey.isNotBlank() && song != null

    // Colors — always "immersive" but adapt for light mode overlay strength
    val overlayAlpha = if (isDark) 0.60f else 0.45f
    val overlayColor = if (isDark) Color.Black.copy(alpha = overlayAlpha) else Color.Black.copy(alpha = overlayAlpha)
    // On light mode with album art, text is still white-ish (album art acts as dark bg)
    val onOverlay     = Color.White
    val onOverlaySub  = Color.White.copy(alpha = 0.65f)
    val onOverlayHint = Color.White.copy(alpha = 0.45f)

    Box(Modifier.fillMaxSize()) {
        // ── Blurred background ─────────────────────────────────────────────
        if (coverUrl != null) {
            AsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(50.dp)
            )
        } else {
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(
                    palette.accent.copy(alpha = 0.7f),
                    palette.background
                ))
            ))
        }
        // Dark overlay — adapts to mode
        Box(Modifier.fillMaxSize().background(overlayColor))

        Row(Modifier.fillMaxSize()) {
            // ── Main player column ────────────────────────────────────────
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 56.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top bar: back + title + queue
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.KeyboardArrowDown, "Back",
                            tint = onOverlay, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text("NOW PLAYING",
                        color = onOverlayHint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.5.sp)
                    Spacer(Modifier.weight(1f))
                    if (lyrics != null) {
                        IconButton(onClick = { showLyrics = !showLyrics; if (showLyrics) showQueue = false }) {
                            Icon(Icons.Default.MusicNote, "Lyrics",
                                tint = if (showLyrics) palette.accent else onOverlay,
                                modifier = Modifier.size(22.dp))
                        }
                    }
                    IconButton(onClick = { showQueue = !showQueue; if (showQueue) showLyrics = false }) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, "Queue",
                            tint = if (showQueue) palette.accent else onOverlay,
                            modifier = Modifier.size(22.dp))
                    }
                }

                Spacer(Modifier.weight(0.25f))

                // Album art
                AsyncImage(
                    model = coverUrl,
                    contentDescription = song?.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(300.dp)
                        .shadow(24.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(NieroSurfaceHigh)
                )

                Spacer(Modifier.weight(0.25f))

                // Track info + love
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            song?.title ?: "—",
                            color = onOverlay,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (song?.artistId != null && song.artist != null) {
                                Text(
                                    song.artist,
                                    color = onOverlaySub,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable {
                                        NavigationState.navigate(Screen.Artist(song.artistId, song.artist))
                                    }
                                )
                            } else {
                                Text(song?.artist ?: "", color = onOverlaySub, fontSize = 15.sp)
                            }
                            if (song?.albumId != null && song.album != null) {
                                Text("·", color = onOverlaySub, fontSize = 15.sp)
                                Text(
                                    song.album,
                                    color = onOverlaySub,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable {
                                        NavigationState.navigate(Screen.Album(song.albumId, song.album))
                                    }
                                )
                            }
                        }
                    }
                    if (canLove) {
                        IconButton(onClick = {
                            scope.launch {
                                if (song != null) {
                                    LastFmClient().loveTrack(song.title, song.artist ?: "", prefs.lastFmSessionKey)
                                    isLoved = !isLoved
                                }
                            }
                        }) {
                            Icon(
                                if (isLoved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                "Love",
                                tint = if (isLoved) palette.accent else onOverlay,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Seek bar
                val progress = if (playerState.durationMs > 0)
                    (playerState.positionMs.toFloat() / playerState.durationMs).coerceIn(0f, 1f)
                else 0f

                Slider(
                    value = progress,
                    onValueChange = { AppState.player.seekTo((it * playerState.durationMs).toLong()) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = onOverlay,
                        activeTrackColor = onOverlay,
                        inactiveTrackColor = onOverlay.copy(alpha = 0.22f)
                    )
                )
                Row(Modifier.fillMaxWidth()) {
                    Text(formatMs(playerState.positionMs), color = onOverlayHint, fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    Text(formatMs(playerState.durationMs), color = onOverlayHint, fontSize = 11.sp)
                }

                Spacer(Modifier.height(20.dp))

                // Playback controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { AppState.player.toggleShuffle() }) {
                        Icon(Icons.Default.Shuffle, "Shuffle",
                            tint = if (playerState.isShuffled) palette.accent else onOverlaySub,
                            modifier = Modifier.size(22.dp))
                    }
                    IconButton(onClick = { AppState.player.playPrev() }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Default.SkipPrevious, "Prev",
                            tint = onOverlay, modifier = Modifier.size(38.dp))
                    }
                    FilledIconButton(
                        onClick = { AppState.player.togglePlayPause() },
                        modifier = Modifier.size(64.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = onOverlay)
                    ) {
                        Icon(
                            if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            "Play/Pause",
                            tint = Color.Black,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    IconButton(onClick = { AppState.player.playNext() }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Default.SkipNext, "Next",
                            tint = onOverlay, modifier = Modifier.size(38.dp))
                    }
                    IconButton(onClick = { AppState.player.cycleRepeat() }) {
                        Icon(
                            if (playerState.repeatMode == 1) Icons.Default.RepeatOne else Icons.Default.Repeat,
                            "Repeat",
                            tint = if (playerState.repeatMode > 0) palette.accent else onOverlaySub,
                            modifier = Modifier.size(22.dp))
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Volume
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.VolumeDown, null,
                        tint = onOverlayHint, modifier = Modifier.size(16.dp))
                    Slider(
                        value = playerState.volume / 100f,
                        onValueChange = { AppState.player.setVolume((it * 100).toInt()) },
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = onOverlay,
                            activeTrackColor = onOverlay,
                            inactiveTrackColor = onOverlay.copy(alpha = 0.22f)
                        )
                    )
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, null,
                        tint = onOverlayHint, modifier = Modifier.size(16.dp))
                }
            }

            // ── Lyrics panel ──────────────────────────────────────────────
            if (showLyrics && lyrics != null) {
                LyricsPanel(
                    lyrics = lyrics!!,
                    positionMs = playerState.positionMs,
                    onOverlay = onOverlay,
                    accent = palette.accent
                )
            }

            // ── Queue panel ───────────────────────────────────────────────
            if (showQueue && playerState.queue.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Text("Queue",
                        color = onOverlay,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
                    HorizontalDivider(color = onOverlay.copy(alpha = 0.12f))
                    LazyColumn {
                        itemsIndexed(playerState.queue) { index, track ->
                            val isCurrent = index == playerState.queueIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isCurrent) onOverlay.copy(alpha = 0.1f) else Color.Transparent)
                                    .clickable { AppState.player.playQueue(playerState.queue, index) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = track.coverArt?.let { client?.coverArtUrl(it) },
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(NieroSurfaceHigh)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(track.title,
                                        color = if (isCurrent) palette.accent else onOverlay,
                                        fontSize = 13.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist ?: "",
                                        color = onOverlaySub,
                                        fontSize = 11.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (isCurrent && playerState.isPlaying) {
                                    Icon(Icons.Default.Equalizer, null,
                                        tint = palette.accent, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsPanel(
    lyrics: StructuredLyrics,
    positionMs: Long,
    onOverlay: Color,
    accent: Color
) {
    val lines = lyrics.line
    if (lines.isEmpty()) return

    val currentIndex = if (lyrics.synced) {
        val adjusted = positionMs + lyrics.offset
        lines.indexOfLast { (it.start ?: 0L) <= adjusted }.coerceAtLeast(0)
    } else -1

    val listState = rememberLazyListState()

    LaunchedEffect(currentIndex) {
        if (lyrics.synced && currentIndex >= 0) {
            listState.animateScrollToItem(
                index = currentIndex.coerceIn(0, lines.size - 1),
                scrollOffset = -120
            )
        }
    }

    Column(
        modifier = Modifier
            .width(320.dp)
            .fillMaxHeight()
            .background(Color.Black.copy(alpha = 0.45f))
    ) {
        Text(
            "Lyrics",
            color = onOverlay,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
        )
        HorizontalDivider(color = onOverlay.copy(alpha = 0.12f))
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(lines) { index, line ->
                val isCurrent = lyrics.synced && index == currentIndex
                Text(
                    text = line.value,
                    color = if (isCurrent) accent else onOverlay.copy(alpha = if (lyrics.synced) 0.45f else 0.85f),
                    fontSize = if (isCurrent) 17.sp else 15.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                    lineHeight = 22.sp
                )
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = ms / 1000
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}
