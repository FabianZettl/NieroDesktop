package dev.neiro.desktop.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import dev.neiro.desktop.ui.theme.NeiroSurfaceHigh
import kotlinx.coroutines.launch

@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    onBack: () -> Unit
) {
    val palette = LocalNeiroPalette.current
    val client  by AppState.client.collectAsState()
    val scope   = rememberCoroutineScope()

    var playlist by remember { mutableStateOf<PlaylistDto?>(null) }
    var loading  by remember { mutableStateOf(true) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    suspend fun reload() { playlist = client?.getPlaylist(playlistId) }

    LaunchedEffect(playlistId) {
        loading = true
        reload()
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
                        .background(NeiroSurfaceHigh)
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { AppState.player.playQueue(songs) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Abspielen")
                    }
                    OutlinedButton(onClick = { showRenameDialog = true }) {
                        Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Umbenennen")
                    }
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Löschen")
                    }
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
                    onClick = { AppState.player.playQueue(songs, index) },
                    onRemove = {
                        scope.launch {
                            client?.removeFromPlaylist(playlistId, listOf(index))
                            reload()
                        }
                    }
                )
            }
        }
    }

    if (showRenameDialog) {
        var newName by remember { mutableStateOf(playlist?.name ?: "") }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Playlist umbenennen") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            client?.renamePlaylist(playlistId, newName)
                            reload()
                        }
                        showRenameDialog = false
                    },
                    enabled = newName.isNotBlank()
                ) { Text("Speichern") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Abbrechen") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("„${playlist?.name}“ löschen?") },
            text = { Text("Diese Playlist wird endgültig gelöscht.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        client?.deletePlaylist(playlistId)
                        onBack()
                    }
                    showDeleteDialog = false
                }) { Text("Löschen", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Abbrechen") }
            }
        )
    }
}

@Composable
private fun PlaylistTrackRow(index: Int, song: SongDto, onClick: () -> Unit, onRemove: () -> Unit) {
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
                .background(NeiroSurfaceHigh)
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

        IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Entfernen",
                tint = palette.textSecondary.copy(alpha = 0.5f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
