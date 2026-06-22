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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.GenreDto
import dev.neiro.desktop.ui.theme.LocalNeiroPalette

@Composable
fun GenresScreen(onGenreClick: (String) -> Unit) {
    val palette = LocalNeiroPalette.current
    val client  by AppState.client.collectAsState()

    var genres  by remember { mutableStateOf<List<GenreDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(client) {
        loading = true
        genres = client?.getGenres()
            ?.filter { it.albumCount > 0 }
            ?.sortedByDescending { it.albumCount }
            ?: emptyList()
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
        Text(
            "Genres",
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

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 180.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(genres, key = { it.value }) { genre ->
                GenreCard(genre, onClick = { onGenreClick(genre.value) })
            }
        }
    }
}

@Composable
private fun GenreCard(genre: GenreDto, onClick: () -> Unit) {
    val palette = LocalNeiroPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(listOf(palette.accent.copy(alpha = 0.7f), palette.surface))
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                genre.value,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${genre.albumCount} Alben",
                color = palette.textPrimary.copy(alpha = 0.7f),
                fontSize = 11.sp
            )
        }
    }
}
