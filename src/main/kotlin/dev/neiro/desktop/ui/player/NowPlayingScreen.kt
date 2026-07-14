package dev.neiro.desktop.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.LastFmClient
import dev.neiro.desktop.data.api.SongDto
import dev.neiro.desktop.data.api.StructuredLyrics
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.ui.NavigationState
import dev.neiro.desktop.ui.Screen
import dev.neiro.desktop.ui.theme.LocalNeiroDarkMode
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroSurfaceHigh
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class NowPlayingTab { QUEUE, LYRICS, SIMILAR }

@Composable
fun NowPlayingScreen(onBack: () -> Unit) {
    val palette     = LocalNeiroPalette.current
    val isDark      = LocalNeiroDarkMode.current
    val playerState by AppState.player.state.collectAsState()
    val positionMs  by AppState.player.positionMs.collectAsState()
    val client      by AppState.client.collectAsState()
    val prefs       by DesktopPreferences.prefs.collectAsState()
    val scope       = rememberCoroutineScope()

    val song     = playerState.currentSong
    val coverUrl = song?.coverArt?.let { client?.coverArtUrl(it, size = 600) }

    var isStarred   by remember(song?.id) { mutableStateOf(song?.starred != null) }
    var lyrics      by remember(song?.id) { mutableStateOf<StructuredLyrics?>(null) }
    var similarSongs by remember(song?.id) { mutableStateOf<List<SongDto>>(emptyList()) }
    var activeTab   by remember { mutableStateOf(NowPlayingTab.QUEUE) }

    val canStar = song != null

    var sleepMenuExpanded by remember { mutableStateOf(false) }
    var nowTick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            nowTick = System.currentTimeMillis()
        }
    }
    val sleepRemainingMin = prefs.sleepTimerEndsAt.takeIf { it > nowTick }
        ?.let { (it - nowTick) / 60_000L + 1 }

    LaunchedEffect(song?.id) {
        lyrics = null
        similarSongs = emptyList()
        val s  = song ?: return@LaunchedEffect
        val c  = client  ?: return@LaunchedEffect
        lyrics = c.getLyrics(s.id)
            ?: dev.neiro.desktop.data.api.LrcLibClient().let { lrclib ->
                val result = lrclib.getLyrics(s.title, s.artist ?: "", s.album, s.duration)
                lrclib.close()
                result
            }
        similarSongs = c.getSimilarSongs(s.id)
    }

    // Subtle gradient background from palette
    val bgGradient = Brush.verticalGradient(
        listOf(
            palette.accent.copy(alpha = if (isDark) 0.12f else 0.07f),
            palette.background
        )
    )

    Row(modifier = Modifier.fillMaxSize().background(bgGradient)) {

        // ── Left column — Art + Info + Controls ───────────────────────────────
        Column(
            modifier = Modifier
                .width(420.dp)
                .fillMaxHeight()
                .padding(horizontal = 40.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Back button + sleep timer
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.KeyboardArrowDown, "Zurück",
                        tint = palette.textSecondary, modifier = Modifier.size(24.dp))
                }
                Box {
                    IconButton(onClick = { sleepMenuExpanded = true }) {
                        Icon(
                            Icons.Default.Bedtime, "Sleep-Timer",
                            tint = if (sleepRemainingMin != null) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = sleepMenuExpanded,
                        onDismissRequest = { sleepMenuExpanded = false },
                        modifier = Modifier.background(if (isDark) palette.surface else Color.White)
                    ) {
                        listOf(15, 30, 45, 60).forEach { min ->
                            DropdownMenuItem(
                                text = { Text("$min Minuten", color = palette.textPrimary, fontSize = 13.sp) },
                                onClick = {
                                    dev.neiro.desktop.player.SleepTimer.set(min)
                                    sleepMenuExpanded = false
                                }
                            )
                        }
                        if (sleepRemainingMin != null) {
                            HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.15f))
                            DropdownMenuItem(
                                text = { Text("Timer beenden (noch $sleepRemainingMin Min.)", color = palette.textPrimary, fontSize = 13.sp) },
                                onClick = {
                                    dev.neiro.desktop.player.SleepTimer.cancel()
                                    sleepMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(0.5f))

            // Album art — crossfades between covers on track change
            Crossfade(targetState = coverUrl, label = "coverArt", modifier = Modifier
                .size(300.dp)
                .shadow(32.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(NeiroSurfaceHigh)
            ) { url ->
                AsyncImage(
                    model = url,
                    contentDescription = song?.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(28.dp))

            // Song title + love button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        song?.title ?: "—",
                        color = palette.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    // Artist — clickable
                    if (song?.artistId != null && song.artist != null) {
                        Text(
                            song.artist,
                            color = palette.accent,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                NavigationState.navigate(Screen.Artist(song.artistId, song.artist))
                            }
                        )
                    } else {
                        Text(song?.artist ?: "", color = palette.textSecondary, fontSize = 15.sp)
                    }
                    // Album — clickable
                    if (song?.albumId != null && song.album != null) {
                        Text(
                            song.album,
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                NavigationState.navigate(Screen.Album(song.albumId, song.album))
                            }
                        )
                    } else {
                        Text(song?.album ?: "", color = palette.textSecondary, fontSize = 13.sp)
                    }
                }

                if (canStar) {
                    var justToggled by remember { mutableStateOf(false) }
                    val scale by animateFloatAsState(
                        targetValue = if (justToggled) 1.3f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        finishedListener = { if (it > 1f) justToggled = false },
                        label = "favoriteScale"
                    )
                    val tint by animateColorAsState(
                        if (isStarred) palette.accent else palette.textSecondary,
                        label = "favoriteTint"
                    )
                    IconButton(onClick = {
                        val s = song ?: return@IconButton
                        justToggled = true
                        scope.launch {
                            isStarred = dev.neiro.desktop.data.FavoritesManager.toggleTrackFavorite(s, isStarred)
                        }
                    }) {
                        Icon(
                            if (isStarred) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            "Favorit",
                            tint = tint,
                            modifier = Modifier.size(22.dp).graphicsLayer(scaleX = scale, scaleY = scale)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Format badges
            val badges = listOfNotNull(
                song?.suffix?.uppercase()?.takeIf { it.isNotBlank() },
                song?.year?.toString()
            )
            if (badges.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    badges.forEach { badge ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.surface)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                badge,
                                color = palette.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Seek bar
            val progress = if (playerState.durationMs > 0)
                (positionMs.toFloat() / playerState.durationMs).coerceIn(0f, 1f)
            else 0f

            Slider(
                value = progress,
                onValueChange = { AppState.player.seekTo((it * playerState.durationMs).toLong()) },
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = palette.textPrimary,
                    activeTrackColor = palette.textPrimary,
                    inactiveTrackColor = palette.textSecondary.copy(alpha = 0.22f)
                )
            )
            Row(Modifier.fillMaxWidth()) {
                Text(formatMs(positionMs), color = palette.textSecondary, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text(formatMs(playerState.durationMs), color = palette.textSecondary, fontSize = 11.sp)
            }

            Spacer(Modifier.height(12.dp))

            // Playback controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { AppState.player.toggleShuffle() }) {
                    Icon(Icons.Default.Shuffle, "Shuffle",
                        tint = if (playerState.isShuffled) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { AppState.player.playPrev() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.SkipPrevious, "Zurück",
                        tint = palette.textPrimary, modifier = Modifier.size(32.dp))
                }
                FilledIconButton(
                    onClick = { AppState.player.togglePlayPause() },
                    modifier = Modifier.size(58.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = palette.textPrimary)
                ) {
                    Crossfade(targetState = playerState.isPlaying, label = "playPause") { isPlaying ->
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            "Play/Pause",
                            tint = if (isDark) Color.Black else Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { AppState.player.playNext() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.SkipNext, "Weiter",
                        tint = palette.textPrimary, modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = { AppState.player.cycleRepeat() }) {
                    Icon(
                        if (playerState.repeatMode == 1) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        "Wiederholen",
                        tint = if (playerState.repeatMode > 0) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.weight(1f))
        }

        // ── Vertical divider ──────────────────────────────────────────────────
        VerticalDivider(
            color = palette.textSecondary.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxHeight().padding(vertical = 24.dp)
        )

        // ── Right column — Tabs ───────────────────────────────────────────────
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            // Tab bar
            val tabTitles = buildList {
                add("Als Nächstes")
                if (lyrics != null) add("Songtexte")
                if (similarSongs.isNotEmpty()) add("Ähnliche")
            }
            val tabEnums = buildList {
                add(NowPlayingTab.QUEUE)
                if (lyrics != null) add(NowPlayingTab.LYRICS)
                if (similarSongs.isNotEmpty()) add(NowPlayingTab.SIMILAR)
            }
            val tabIndex = tabEnums.indexOf(activeTab).coerceAtLeast(0)

            TabRow(
                selectedTabIndex = tabIndex,
                containerColor = Color.Transparent,
                contentColor = palette.accent,
                divider = {
                    HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.15f))
                }
            ) {
                tabTitles.forEachIndexed { i, title ->
                    Tab(
                        selected = tabIndex == i,
                        onClick  = { activeTab = tabEnums[i] },
                        text = {
                            Text(
                                title.uppercase(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                        },
                        selectedContentColor = palette.accent,
                        unselectedContentColor = palette.textSecondary
                    )
                }
            }

            // Tab content
            when (activeTab) {
                NowPlayingTab.QUEUE ->
                    QueueContent(playerState.queue, playerState.queueIndex, client?.let { c ->
                        { id: String -> c.coverArtUrl(id) }
                    })
                NowPlayingTab.LYRICS ->
                    if (lyrics != null) LyricsContent(lyrics!!, positionMs, palette.accent, palette.textPrimary, palette.textSecondary)
                NowPlayingTab.SIMILAR ->
                    SimilarContent(similarSongs, client?.let { c -> { id: String -> c.coverArtUrl(id) } })
            }
        }
    }
}

// ── Queue tab ─────────────────────────────────────────────────────────────────

@Composable
private fun QueueContent(
    queue: List<SongDto>,
    currentIndex: Int,
    coverUrlProvider: ((String) -> String)?
) {
    val palette = LocalNeiroPalette.current
    LazyColumn(
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        itemsIndexed(queue) { index, track ->
            val isCurrent = index == currentIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isCurrent) palette.accent.copy(alpha = 0.1f) else Color.Transparent)
                    .clickable { AppState.player.playQueue(queue, index) }
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = track.coverArt?.let { coverUrlProvider?.invoke(it) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(6.dp)).background(NeiroSurfaceHigh)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        track.title,
                        color = if (isCurrent) palette.accent else palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(track.artist ?: "", color = palette.textSecondary, fontSize = 11.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (isCurrent) {
                    Icon(Icons.Default.Equalizer, null,
                        tint = palette.accent, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

// ── Lyrics tab ────────────────────────────────────────────────────────────────

@Composable
private fun LyricsContent(
    lyrics: StructuredLyrics,
    positionMs: Long,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color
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
                currentIndex.coerceIn(0, lines.size - 1),
                scrollOffset = -160
            )
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(lines) { index, line ->
            val isCurrent = lyrics.synced && index == currentIndex
            Text(
                text = line.value,
                color = when {
                    isCurrent -> textPrimary
                    lyrics.synced -> textSecondary.copy(alpha = 0.4f)
                    else -> textSecondary.copy(alpha = 0.85f)
                },
                fontSize = if (isCurrent) 22.sp else 20.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                lineHeight = 28.sp
            )
        }
    }
}

// ── Similar songs tab ─────────────────────────────────────────────────────────

@Composable
private fun SimilarContent(
    songs: List<SongDto>,
    coverUrlProvider: ((String) -> String)?
) {
    val palette = LocalNeiroPalette.current
    LazyColumn(
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        itemsIndexed(songs) { index, song ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppState.player.playQueue(songs, index) }
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = song.coverArt?.let { coverUrlProvider?.invoke(it) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(6.dp)).background(NeiroSurfaceHigh)
                )
                Column(Modifier.weight(1f)) {
                    Text(song.title, color = palette.textPrimary, fontSize = 13.sp,
                        fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist ?: "", color = palette.textSecondary, fontSize = 11.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val dur = song.duration
                if (dur > 0) {
                    Text("%d:%02d".format(dur / 60, dur % 60),
                        color = palette.textSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = ms / 1000
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}
