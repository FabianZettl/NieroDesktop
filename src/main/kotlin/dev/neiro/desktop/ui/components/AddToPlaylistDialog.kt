package dev.neiro.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.PlaylistDto
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import kotlinx.coroutines.launch

/** Dialog to add one or more songs to an existing or brand-new playlist. */
@Composable
fun AddToPlaylistDialog(songIds: List<String>, onDismiss: () -> Unit) {
    val palette = LocalNeiroPalette.current
    val client by AppState.client.collectAsState()
    val scope = rememberCoroutineScope()

    var playlists by remember { mutableStateOf<List<PlaylistDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var newName by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        playlists = client?.getPlaylists() ?: emptyList()
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Zu Playlist hinzufügen") },
        text = {
            Column {
                if (feedback != null) {
                    Text(feedback!!, color = palette.accent, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                } else if (loading) {
                    Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(24.dp))
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            placeholder = { Text("Neue Playlist…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val name = newName
                                scope.launch {
                                    client?.createPlaylist(name, songIds)
                                    feedback = "Zu „$name“ hinzugefügt"
                                }
                            },
                            enabled = newName.isNotBlank()
                        ) { Icon(Icons.Default.Add, "Erstellen & hinzufügen") }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (playlists.isEmpty()) {
                        Text("Keine Playlists vorhanden", color = palette.textSecondary, fontSize = 13.sp)
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                            items(playlists, key = { it.id }) { pl ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            scope.launch {
                                                client?.addToPlaylist(pl.id, songIds)
                                                feedback = "Zu „${pl.name}“ hinzugefügt"
                                            }
                                        }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(pl.name, color = palette.textPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Text("${pl.songCount}", color = palette.textSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (feedback != null) "Fertig" else "Abbrechen") }
        }
    )
}
