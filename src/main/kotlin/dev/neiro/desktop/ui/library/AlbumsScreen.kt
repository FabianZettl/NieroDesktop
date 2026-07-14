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
import dev.neiro.desktop.ui.theme.NeiroSurfaceHigh

@Composable
fun AlbumsScreen(genre: String? = null, onAlbumClick: (AlbumDto) -> Unit = {}) {
    val palette = LocalNeiroPalette.current
    val client by AppState.client.collectAsState()

    var albums by remember { mutableStateOf<List<AlbumDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var offset by remember { mutableStateOf(0) }
    val pageSize = 50

    suspend fun loadMore() {
        val c = client ?: return
        val page = if (genre != null) {
            c.getAlbumsByGenre(genre, pageSize)
        } else {
            c.getAlbumList("alphabeticalByName", pageSize, offset)
        }
        albums = if (genre != null) page else albums + page
        offset += page.size
        loading = false
    }

    LaunchedEffect(client, genre) {
        albums = emptyList()
        offset = 0
        loading = true
        loadMore()
    }

    val title = if (genre != null) genre else "Alben"

    Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
        Text(
            title,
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
            items(albums, key = { it.id }) { album ->
                AlbumGridItem(album, album.coverArt?.let { client?.coverArtUrl(it) }) {
                    onAlbumClick(album)
                }
            }
            item {
                LaunchedEffect(Unit) { loadMore() }
                Box(Modifier.height(40.dp))
            }
        }
    }
}

@Composable
private fun AlbumGridItem(album: AlbumDto, coverUrl: String?, onClick: () -> Unit) {
    val palette = LocalNeiroPalette.current
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        AsyncImage(
            model = coverUrl,
            contentDescription = album.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(NeiroSurfaceHigh)
        )
        Spacer(Modifier.height(6.dp))
        Text(album.name, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album.artist ?: "", color = palette.textSecondary, fontSize = 12.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
