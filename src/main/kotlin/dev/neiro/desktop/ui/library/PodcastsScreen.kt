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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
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
    var opmlBusy by remember { mutableStateOf(false) }
    var opmlMessage by remember { mutableStateOf<String?>(null) }
    var opmlFailed by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Podcasts, null, tint = palette.accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Text("Podcasts", color = palette.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(
                enabled = !opmlBusy,
                onClick = {
                    val file = pickOpmlFile(forSave = false) ?: return@IconButton
                    opmlBusy = true
                    opmlMessage = null
                    scope.launch {
                        val result = runCatching { PodcastRepository.importOpml(file.readText()) }
                        result.onSuccess { r ->
                            opmlFailed = r.failed > 0 && r.added == 0
                            opmlMessage = "Imported ${r.added}, ${r.alreadySubscribed} already subscribed" +
                                if (r.failed > 0) ", ${r.failed} failed" else ""
                        }.onFailure {
                            opmlFailed = true
                            opmlMessage = "Could not read OPML file: ${it.message}"
                        }
                        subs = PodcastRepository.loadSubscriptions()
                        opmlBusy = false
                    }
                }
            ) {
                Icon(Icons.Default.FileUpload, "Import OPML", tint = palette.textSecondary)
            }
            IconButton(
                enabled = !opmlBusy && subs.isNotEmpty(),
                onClick = {
                    val file = pickOpmlFile(forSave = true) ?: return@IconButton
                    runCatching { file.writeText(PodcastRepository.exportOpml()) }
                        .onSuccess { opmlFailed = false; opmlMessage = "Exported ${subs.size} subscription${if (subs.size == 1) "" else "s"} to ${file.name}" }
                        .onFailure { opmlFailed = true; opmlMessage = "Could not write OPML file: ${it.message}" }
                }
            ) {
                Icon(Icons.Default.FileDownload, "Export OPML", tint = palette.textSecondary)
            }
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, "Podcast abonnieren", tint = palette.accent)
            }
        }

        opmlMessage?.let { msg ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (opmlFailed) Icons.Default.Error else Icons.Default.CheckCircle,
                    null,
                    tint = if (opmlFailed) androidx.compose.ui.graphics.Color(0xFFE57373) else androidx.compose.ui.graphics.Color(0xFF4CAF50),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(msg, color = palette.textSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { opmlMessage = null }) { Text("Dismiss", color = palette.accent, fontSize = 12.sp) }
            }
        }
        if (opmlBusy) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                color = palette.accent
            )
            Spacer(Modifier.height(8.dp))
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

/** Native file dialog restricted to .opml/.xml. Returns null if cancelled. */
private fun pickOpmlFile(forSave: Boolean): java.io.File? {
    val mode = if (forSave) java.awt.FileDialog.SAVE else java.awt.FileDialog.LOAD
    val dialog = java.awt.FileDialog(null as java.awt.Frame?, if (forSave) "Export Podcasts as OPML" else "Import OPML", mode)
    if (forSave) dialog.file = "neiro-podcasts.opml"
    else dialog.setFilenameFilter { _, name -> name.lowercase().let { it.endsWith(".opml") || it.endsWith(".xml") } }
    dialog.isVisible = true
    val name = dialog.file ?: return null
    val dir = dialog.directory ?: return null
    return java.io.File(dir, name)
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
