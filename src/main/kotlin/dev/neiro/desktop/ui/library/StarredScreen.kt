package dev.neiro.desktop.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.SongDto
import dev.neiro.desktop.data.api.StarredResult
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroSurfaceHigh

@Composable
fun StarredScreen() {
    val palette = LocalNeiroPalette.current
    val client  by AppState.client.collectAsState()

    var starred by remember { mutableStateOf(StarredResult()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(client) {
        loading = true
        starred = client?.getStarred() ?: StarredResult()
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Favorite, null, tint = palette.accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Text("Favoriten", color = palette.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent)
            }
            return@Column
        }

        val songs = starred.song
        if (songs.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Keine Favoriten vorhanden", color = palette.textSecondary, fontSize = 15.sp)
            }
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
                StarredSongRow(
                    index = index + 1,
                    song = song,
                    onClick = { AppState.player.playQueue(songs, index) }
                )
            }
        }
    }
}

@Composable
private fun StarredSongRow(index: Int, song: SongDto, onClick: () -> Unit) {
    val palette = LocalNeiroPalette.current
    val client  by AppState.client.collectAsState()
    var hovered by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (hovered) palette.surface.copy(alpha = 0.5f) else palette.background)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            Text(
                "$index",
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal
            )
        }

        AsyncImage(
            model = song.coverArt?.let { client?.coverArtUrl(it, size = 80) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(NieroSurfaceHigh)
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                song.title,
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                listOfNotNull(song.artist, song.album).joinToString(" · "),
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val dur = song.duration
        if (dur > 0) {
            Text(
                "%d:%02d".format(dur / 60, dur % 60),
                color = palette.textSecondary,
                fontSize = 12.sp
            )
        }
    }
}
