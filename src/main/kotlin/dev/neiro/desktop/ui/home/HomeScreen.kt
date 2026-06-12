package dev.neiro.desktop.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import dev.neiro.desktop.data.api.SubsonicClient
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroSurfaceHigh
import kotlinx.coroutines.launch

@Composable
fun HomeScreen() {
    val palette = LocalNeiroPalette.current
    val client by AppState.client.collectAsState()
    val scope = rememberCoroutineScope()

    var recentAlbums by remember { mutableStateOf<List<AlbumDto>>(emptyList()) }
    var frequentAlbums by remember { mutableStateOf<List<AlbumDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(client) {
        val c = client ?: return@LaunchedEffect
        loading = true
        launch { recentAlbums = c.getAlbumList("newest", 20) }
        launch { frequentAlbums = c.getAlbumList("frequent", 20) }
        loading = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.background),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Text(
                text = "Home",
                color = palette.textPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 16.dp)
            )
        }

        if (loading && recentAlbums.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
            }
        }

        if (recentAlbums.isNotEmpty()) {
            item {
                HomeSection(
                    title = "Recently Added",
                    albums = recentAlbums,
                    client = client
                )
            }
        }

        if (frequentAlbums.isNotEmpty()) {
            item {
                HomeSection(
                    title = "Most Played",
                    albums = frequentAlbums,
                    client = client
                )
            }
        }
    }
}

@Composable
private fun HomeSection(title: String, albums: List<AlbumDto>, client: SubsonicClient?) {
    val palette = LocalNeiroPalette.current
    Column {
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 24.dp, bottom = 12.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(albums) { album ->
                AlbumCard(album = album, client = client)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AlbumCard(album: AlbumDto, client: SubsonicClient?) {
    val palette = LocalNeiroPalette.current
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .width(160.dp)
            .clickable {
                scope.launch {
                    val full = client?.getAlbum(album.id)
                    val songs = full?.song ?: return@launch
                    AppState.player.playQueue(songs, 0)
                }
            }
    ) {
        val coverUrl = album.coverArt?.let { client?.coverArtUrl(it) }
        AsyncImage(
            model = coverUrl,
            contentDescription = album.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(160.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(NieroSurfaceHigh)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = album.name,
            color = palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.artist ?: "",
            color = palette.textSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
