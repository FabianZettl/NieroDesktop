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
import dev.neiro.desktop.data.api.AlbumDto
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroSurfaceHigh
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen() {
    val palette = LocalNeiroPalette.current
    val client by AppState.client.collectAsState()
    val scope = rememberCoroutineScope()

    var albums by remember { mutableStateOf<List<AlbumDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var offset by remember { mutableStateOf(0) }
    val pageSize = 50

    suspend fun loadMore() {
        val c = client ?: return
        val page = c.getAlbumList("alphabeticalByName", pageSize, offset)
        albums = albums + page
        offset += page.size
        loading = false
    }

    LaunchedEffect(client) {
        albums = emptyList()
        offset = 0
        loading = true
        loadMore()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(palette.background)
    ) {
        Text(
            text = "Library",
            color = palette.textPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 16.dp)
        )

        if (loading && albums.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent)
            }
            return@Column
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            items(albums) { album ->
                AlbumGridItem(album = album, coverUrl = album.coverArt?.let { client?.coverArtUrl(it) }) {
                    scope.launch {
                        val full = client?.getAlbum(album.id)
                        val songs = full?.song ?: return@launch
                        AppState.player.playQueue(songs, 0)
                    }
                }
            }
            // Load more sentinel
            item {
                LaunchedEffect(Unit) {
                    loadMore()
                }
                Box(Modifier.height(40.dp))
            }
        }
    }
}

@Composable
private fun AlbumGridItem(album: AlbumDto, coverUrl: String?, onClick: () -> Unit) {
    val palette = LocalNeiroPalette.current
    Column(
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = coverUrl,
            contentDescription = album.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(NieroSurfaceHigh)
        )
        Spacer(Modifier.height(6.dp))
        Text(album.name, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album.artist ?: "", color = palette.textSecondary, fontSize = 12.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
