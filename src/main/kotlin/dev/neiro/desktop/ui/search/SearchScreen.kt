package dev.neiro.desktop.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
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
import dev.neiro.desktop.data.api.SearchResult
import dev.neiro.desktop.data.api.SongDto
import dev.neiro.desktop.ui.NavigationState
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroSurfaceHigh
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    onAlbumClick: (dev.neiro.desktop.data.api.AlbumDto) -> Unit = {},
    onArtistClick: (dev.neiro.desktop.data.api.ArtistDto) -> Unit = {}
) {
    val palette = LocalNeiroPalette.current
    val client by AppState.client.collectAsState()
    val scope = rememberCoroutineScope()

    val query = NavigationState.searchQuery
    var result by remember { mutableStateOf<SearchResult?>(null) }
    var loading by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(query) {
        searchJob?.cancel()
        if (query.isBlank()) { result = null; return@LaunchedEffect }
        searchJob = scope.launch {
            delay(200)
            loading = true
            result = client?.search(query)
            loading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(palette.background)
    ) {
        Text(
            text = if (query.isBlank()) "Suchen" else "Ergebnisse f\u00fcr \u201e$query\u201c",
            color = palette.textPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 16.dp)
        )

        Spacer(Modifier.height(8.dp))

        if (loading) {
            Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(24.dp))
            }
        }

        result?.let { r ->
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                if (r.song.isNotEmpty()) {
                    item {
                        SectionHeader("Songs")
                    }
                    itemsIndexed(r.song, key = { _, song -> song.id }) { index, song ->
                        SongRow(song = song, client = client?.let { c ->
                            { id -> c.coverArtUrl(id) }
                        }) {
                            AppState.player.playQueue(r.song, index)
                        }
                    }
                }
                if (r.album.isNotEmpty()) {
                    item { SectionHeader("Albums") }
                    items(r.album, key = { it.id }) { album ->
                        val coverUrl = album.coverArt?.let { client?.coverArtUrl(it) }
                        SearchResultRow(
                            imageUrl = coverUrl,
                            title = album.name,
                            subtitle = album.artist ?: "",
                            roundImage = false
                        ) { onAlbumClick(album) }
                    }
                }
                if (r.artist.isNotEmpty()) {
                    item { SectionHeader("Artists") }
                    items(r.artist, key = { it.id }) { artist ->
                        val coverUrl = artist.coverArt?.let { client?.coverArtUrl(it) }
                        SearchResultRow(
                            imageUrl = coverUrl,
                            title = artist.name,
                            subtitle = "${artist.albumCount} albums",
                            roundImage = true
                        ) { onArtistClick(artist) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    val palette = LocalNeiroPalette.current
    Text(
        text = title,
        color = palette.textPrimary,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun SongRow(song: SongDto, client: ((String) -> String)?, onClick: () -> Unit) {
    val palette = LocalNeiroPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val coverUrl = song.coverArt?.let { client?.invoke(it) }
        AsyncImage(
            model = coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(NeiroSurfaceHigh)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(song.title, color = palette.textPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${song.artist ?: ""}${if (song.album != null) " · ${song.album}" else ""}",
                color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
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

@Composable
private fun SearchResultRow(
    imageUrl: String?,
    title: String,
    subtitle: String,
    roundImage: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalNeiroPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val shape = if (roundImage) CircleShape else RoundedCornerShape(6.dp)
        AsyncImage(
            model = imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(44.dp).clip(shape).background(NeiroSurfaceHigh)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.textPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
