package dev.neiro.desktop.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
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
import dev.neiro.desktop.data.podcast.PodcastEpisode
import dev.neiro.desktop.data.podcast.PodcastRepository
import dev.neiro.desktop.data.podcast.PodcastSubscription
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroSurfaceHigh
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PodcastsScreen(onOpen: (PodcastSubscription) -> Unit) {
    val palette = LocalNeiroPalette.current
    val scope = rememberCoroutineScope()

    var subs by remember { mutableStateOf(PodcastRepository.loadSubscriptions()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var addError by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Podcasts, null, tint = palette.accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Text("Podcasts", color = palette.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, "Podcast abonnieren", tint = palette.accent)
            }
        }

        if (subs.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Keine Podcasts abonniert.\nÜber + einen RSS-Feed hinzufügen.",
                    color = palette.textSecondary,
                    fontSize = 15.sp
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(subs, key = { it.id }) { sub ->
                    PodcastRow(
                        sub = sub,
                        onClick = { onOpen(sub) },
                        onDelete = {
                            PodcastRepository.removeSubscription(sub.id)
                            subs = PodcastRepository.loadSubscriptions()
                        }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        var feedUrl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { if (!adding) showAddDialog = false },
            title = { Text("Podcast abonnieren") },
            text = {
                Column {
                    OutlinedTextField(
                        value = feedUrl,
                        onValueChange = { feedUrl = it; addError = null },
                        label = { Text("RSS-Feed-URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (addError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(addError!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        adding = true
                        scope.launch {
                            val result = PodcastRepository.addSubscription(feedUrl.trim())
                            adding = false
                            result.onSuccess {
                                subs = PodcastRepository.loadSubscriptions()
                                showAddDialog = false
                            }.onFailure {
                                addError = it.message ?: "Feed konnte nicht geladen werden"
                            }
                        }
                    },
                    enabled = feedUrl.isNotBlank() && !adding
                ) {
                    if (adding) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("Abonnieren")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }, enabled = !adding) { Text("Abbrechen") }
            }
        )
    }
}

@Composable
private fun PodcastRow(sub: PodcastSubscription, onClick: () -> Unit, onDelete: () -> Unit) {
    val palette = LocalNeiroPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (sub.imageUrl != null) {
            AsyncImage(
                model = sub.imageUrl,
                contentDescription = sub.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(NeiroSurfaceHigh)
            )
        } else {
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape).background(palette.accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Podcasts, null, tint = palette.accent, modifier = Modifier.size(22.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(sub.title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!sub.author.isNullOrBlank()) {
                Text(sub.author, color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Delete, "Abbestellen", tint = palette.textSecondary.copy(alpha = 0.6f), modifier = Modifier.size(17.dp))
        }
    }
}

// ── Detail: episode list ────────────────────────────────────────────────────────

@Composable
fun PodcastDetailScreen(subscriptionId: String, onBack: () -> Unit) {
    val palette = LocalNeiroPalette.current
    val sub = remember(subscriptionId) { PodcastRepository.loadSubscriptions().firstOrNull { it.id == subscriptionId } }
    var episodes by remember { mutableStateOf<List<PodcastEpisode>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(subscriptionId) {
        loading = true
        episodes = sub?.let { PodcastRepository.fetchEpisodes(it) } ?: emptyList()
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (sub?.imageUrl != null) {
                AsyncImage(
                    model = sub.imageUrl,
                    contentDescription = sub.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).background(NeiroSurfaceHigh)
                )
                Spacer(Modifier.width(16.dp))
            }
            Column {
                Text(sub?.title ?: "Podcast", color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (!sub?.author.isNullOrBlank()) {
                    Text(sub?.author.orEmpty(), color = palette.textSecondary, fontSize = 13.sp)
                }
            }
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent)
            }
        } else if (episodes.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Keine Episoden gefunden", color = palette.textSecondary, fontSize = 14.sp)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp)) {
                items(episodes, key = { it.guid }) { ep ->
                    EpisodeRow(ep, sub?.title ?: "") {
                        AppState.player.playUrl(ep.audioUrl, ep.title, artist = sub?.title)
                    }
                    HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.08f), thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(episode: PodcastEpisode, podcastTitle: String, onPlay: () -> Unit) {
    val palette = LocalNeiroPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(episode.title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(
                episode.pubDateMs?.let { SimpleDateFormat("d MMM yyyy", Locale.GERMAN).format(Date(it)) },
                episode.durationSeconds?.let { "%d:%02d".format(it / 60, it % 60) }
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(meta, color = palette.textSecondary, fontSize = 12.sp)
            }
        }
        IconButton(onClick = onPlay, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.PlayArrow, "Abspielen", tint = palette.accent, modifier = Modifier.size(22.dp))
        }
    }
}
