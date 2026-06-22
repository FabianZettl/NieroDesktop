package dev.neiro.desktop.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.PlaylistDto
import dev.neiro.desktop.data.api.SongDto
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroSurfaceHigh

@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    onBack: () -> Unit
) {
    val palette = LocalNeiroPalette.current
    val client  by AppState.client.collectAsState()

    var playlist by remember { mutableStateOf<PlaylistDto?>(null) }
    var loading  by remember { mutableStateOf(true) }

    LaunchedEffect(playlistId) {
        loading = true
        playlist = client?.getPlaylist(playlistId)
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
        if (loading || playlist == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent)
            }
            return@Column
        }

        val pl    = playlist!!
        val songs = pl.entry

        // ── Header ────────────────────────────────────────────────────────────
        Row(
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 28.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Playlist cover (or icon placeholder)
            val coverUrl = pl.coverArt?.let { client?.coverArtUrl(it, size = 300) }
            if (coverUrl != null) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = pl.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(160.dp)
                        .shadow(16.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(NieroSurfaceHigh)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .shadow(16.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.QueueMusic,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(56.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "WIEDERGABELISTE",
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Text(
                    pl.name,
                    color = palette.textPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${pl.songCount} Titel",
                    color = palette.textSecondary,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { AppState.player.playQueue(songs) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Abspielen")
                }
            }
        }

        HorizontalDivider(
            color = palette.textSecondary.copy(alpha = 0.12f),
            modifier = Modifier.padding(horizontal = 32.dp)
        )

        // ── Column headers ────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 40.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("#", color = palette.textSecondary, fontSize = 12.sp,
                modifier = Modifier.width(32.dp))
            Text("Titel", color = palette.textSecondary, fontSize = 12.sp,
                modifier = Modifier.weight(1f))
            Text("Album", color = palette.textSecondary, fontSize = 12.sp,
                modifier = Modifier.width(180.dp))
            Text("Dauer", color = palette.textSecondary, fontSize = 12.sp,
                modifier = Modifier.width(48.dp))
        }

        HorizontalDivider(
            color = palette.textSecondary.copy(alpha = 0.08f),
            modifier = Modifier.padding(horizontal = 32.dp)
        )

        // ── Track list ────────────────────────────────────────────────────────
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(songs, key = { i, s -> "${i}_${s.id}" }) { index, song ->
                PlaylistTrackRow(
                    index  = index + 1,
                    song   = song,
                    onClick = { AppState.player.playQueue(songs, index) }
                )
            }
        }
    }
}

@Composable
private fun PlaylistTrackRow(index: Int, song: SongDto, onClick: () -> Unit) {
    val palette = LocalNeiroPalette.current
    val client  by AppState.client.collectAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "$index",
            color = palette.textSecondary,
            fontSize = 13.sp,
            modifier = Modifier.width(32.dp)
        )

        AsyncImage(
            model = song.coverArt?.let { client?.coverArtUrl(it, size = 80) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(NieroSurfaceHigh)
        )
        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                song.title,
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                song.artist ?: "",
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            song.album ?: "",
            color = palette.textSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(180.dp)
        )

        val dur = song.duration
        Text(
            if (dur > 0) "%d:%02d".format(dur / 60, dur % 60) else "—",
            color = palette.textSecondary,
            fontSize = 12.sp,
            modifier = Modifier.width(48.dp)
        )
    }
}
