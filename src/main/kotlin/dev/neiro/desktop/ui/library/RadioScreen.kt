package dev.neiro.desktop.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.api.RadioStationDto
import dev.neiro.desktop.ui.theme.LocalNeiroPalette

@Composable
fun RadioScreen() {
    val palette = LocalNeiroPalette.current
    val client  by AppState.client.collectAsState()

    var stations by remember { mutableStateOf<List<RadioStationDto>>(emptyList()) }
    var loading  by remember { mutableStateOf(true) }

    LaunchedEffect(client) {
        loading = true
        stations = client?.getRadioStations() ?: emptyList()
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Radio, null, tint = palette.accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Text("Radiosender", color = palette.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent)
            }
            return@Column
        }

        if (stations.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Keine Radiosender konfiguriert.\nFüge Sender in Navidrome hinzu.",
                    color = palette.textSecondary,
                    fontSize = 15.sp
                )
            }
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(stations, key = { it.id }) { station ->
                RadioStationRow(station)
            }
        }
    }
}

@Composable
private fun RadioStationRow(station: RadioStationDto) {
    val palette = LocalNeiroPalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { AppState.player.playUrl(station.streamUrl, station.name) }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Radio,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                station.name,
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!station.homePageUrl.isNullOrBlank()) {
                Text(
                    station.homePageUrl,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = { AppState.player.playUrl(station.streamUrl, station.name) },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                Icons.Default.PlayArrow,
                contentDescription = "Abspielen",
                tint = palette.accent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
