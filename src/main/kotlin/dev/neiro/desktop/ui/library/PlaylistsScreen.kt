package dev.neiro.desktop.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import dev.neiro.desktop.data.api.PlaylistDto
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroSurfaceHigh
import kotlinx.coroutines.launch

@Composable
fun PlaylistsScreen() {
    val palette = LocalNeiroPalette.current
    val client by AppState.client.collectAsState()
    val scope = rememberCoroutineScope()

    var playlists by remember { mutableStateOf<List<PlaylistDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(client) {
        loading = true
        playlists = client?.getPlaylists() ?: emptyList()
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
        Text(
            "Playlists",
            color = palette.textPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 16.dp)
        )

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent)
            }
            return@Column
        }

        if (playlists.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No playlists found", color = palette.textSecondary, fontSize = 15.sp)
            }
            return@Column
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 180.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            items(playlists, key = { it.id }) { playlist ->
                PlaylistCard(playlist, client?.coverArtUrl(playlist.coverArt ?: "")) {
                    scope.launch {
                        val full = client?.getPlaylist(playlist.id)
                        full?.entry?.let { AppState.player.playQueue(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistCard(playlist: PlaylistDto, coverUrl: String?, onClick: () -> Unit) {
    val palette = LocalNeiroPalette.current
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        AsyncImage(
            model = coverUrl,
            contentDescription = playlist.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(NieroSurfaceHigh)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            playlist.name,
            color = palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            "${playlist.songCount} songs",
            color = palette.textSecondary,
            fontSize = 12.sp
        )
    }
}
