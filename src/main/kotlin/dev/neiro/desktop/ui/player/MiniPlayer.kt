package dev.neiro.desktop.ui.player

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.neiro.desktop.AppState
import dev.neiro.desktop.ui.NavigationState
import dev.neiro.desktop.ui.Screen
import dev.neiro.desktop.ui.theme.LocalNeiroDarkMode
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroSurfaceHigh

@Composable
fun MiniPlayer() {
    val palette = LocalNeiroPalette.current
    val isDark   = LocalNeiroDarkMode.current
    val playerState by AppState.player.state.collectAsState()
    val client by AppState.client.collectAsState()

    val song = playerState.currentSong ?: return

    val cardShape   = RoundedCornerShape(20.dp)
    val glassColor  = if (isDark) palette.surface.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.94f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f)     else Color.Black.copy(alpha = 0.06f)

    // Outer box adds the floating margin; inner Column is the pill
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 16.dp, shape = cardShape, ambientColor = Color.Black.copy(0.25f))
                .clip(cardShape)
                .background(glassColor)
                .border(0.5.dp, borderColor, cardShape)
                .clickable { NavigationState.navigate(Screen.NowPlaying) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Album art
                val coverUrl = song.coverArt?.let { client?.coverArtUrl(it) }
                AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(4.dp, RoundedCornerShape(8.dp))
                        .clip(RoundedCornerShape(8.dp))
                        .background(NeiroSurfaceHigh)
                )
                Spacer(Modifier.width(12.dp))

                // Track info
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        song.artist ?: "",
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Playback controls — stop click from propagating to NowPlaying
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { AppState.player.playPrev() }) {
                        Icon(
                            Icons.Default.SkipPrevious, "Previous",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(50))
                            .background(palette.accent)
                            .clickable(onClick = { AppState.player.togglePlayPause() }),
                        contentAlignment = Alignment.Center
                    ) {
                        Crossfade(targetState = playerState.isPlaying, label = "miniPlayPause") { isPlaying ->
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                "Play/Pause",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    IconButton(onClick = { AppState.player.playNext() }) {
                        Icon(
                            Icons.Default.SkipNext, "Next",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Volume
                Icon(
                    Icons.AutoMirrored.Filled.VolumeUp, null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Slider(
                    value = playerState.volume / 100f,
                    onValueChange = { AppState.player.setVolume((it * 100).toInt()) },
                    modifier = Modifier.width(72.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.textSecondary.copy(alpha = 0.25f)
                    )
                )
            }

            // Progress bar — thin colored line at bottom of pill. Isolated into its own
            // composable so the 4x/sec position tick only recomposes this thin box, not
            // the whole MiniPlayer (art, buttons, volume slider).
            if (playerState.durationMs > 0) {
                MiniPlayerProgressBar(durationMs = playerState.durationMs, accent = palette.accent, track = palette.textSecondary.copy(alpha = 0.15f))
            }
        }
    }
}

@Composable
private fun MiniPlayerProgressBar(durationMs: Long, accent: Color, track: Color) {
    val positionMs by AppState.player.positionMs.collectAsState()
    val progress = (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(track)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .fillMaxHeight()
                .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                .background(accent)
        )
    }
}
