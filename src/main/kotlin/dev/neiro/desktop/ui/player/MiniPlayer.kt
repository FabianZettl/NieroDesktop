package dev.neiro.desktop.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import dev.neiro.desktop.player.PlayerState
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroDivider
import dev.neiro.desktop.ui.theme.NieroSurface
import dev.neiro.desktop.ui.theme.NieroSurfaceHigh

@Composable
fun MiniPlayer() {
    val palette = LocalNeiroPalette.current
    val playerState by AppState.player.state.collectAsState()
    val client by AppState.client.collectAsState()

    val song = playerState.currentSong ?: return

    Column {
        HorizontalDivider(color = NieroDivider, thickness = 0.5.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .background(NieroSurface)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Album art
            val coverUrl = song.coverArt?.let { client?.coverArtUrl(it) }
            AsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(NieroSurfaceHigh)
            )
            Spacer(Modifier.width(12.dp))

            // Track info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song.title,
                    color = palette.textPrimary,
                    fontSize = 14.sp,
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

            // Controls
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { AppState.player.playPrev() }) {
                    Icon(Icons.Default.SkipPrevious, "Previous", tint = palette.textPrimary, modifier = Modifier.size(28.dp))
                }
                IconButton(onClick = { AppState.player.togglePlayPause() }) {
                    Icon(
                        if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        "Play/Pause",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }
                IconButton(onClick = { AppState.player.playNext() }) {
                    Icon(Icons.Default.SkipNext, "Next", tint = palette.textPrimary, modifier = Modifier.size(28.dp))
                }
            }

            Spacer(Modifier.width(16.dp))

            // Volume
            Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            Slider(
                value = playerState.volume / 100f,
                onValueChange = { AppState.player.setVolume((it * 100).toInt()) },
                modifier = Modifier.width(80.dp),
                colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
            )
        }

        // Progress bar
        if (playerState.durationMs > 0) {
            Slider(
                value = (playerState.positionMs.toFloat() / playerState.durationMs).coerceIn(0f, 1f),
                onValueChange = { AppState.player.seekTo((it * playerState.durationMs).toLong()) },
                modifier = Modifier.fillMaxWidth().height(4.dp).padding(horizontal = 0.dp),
                colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
            )
        }
    }
}
