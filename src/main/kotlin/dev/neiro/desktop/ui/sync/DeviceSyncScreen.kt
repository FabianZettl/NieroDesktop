package dev.neiro.desktop.ui.sync

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.sync.DeviceSyncEngine
import dev.neiro.desktop.sync.SyncProgress
import dev.neiro.desktop.ui.theme.LocalNeiroDarkMode
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import kotlinx.coroutines.MainScope

@Composable
fun DeviceSyncScreen() {
    val palette  = LocalNeiroPalette.current
    val isDark   = LocalNeiroDarkMode.current
    val prefs    by DesktopPreferences.prefs.collectAsState()
    val progress by DeviceSyncEngine.progress.collectAsState()
    val client   by AppState.client.collectAsState()

    val cardBg     = if (isDark) palette.surface.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.82f)
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

    Column(Modifier.fillMaxSize()) {
        // ── Scrollable settings ───────────────────────────────────────────────
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Device Sync", color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                "Sync your library to a Rockbox device or any mounted folder.",
                color = palette.textSecondary, fontSize = 13.sp
            )

            // ── Device path ───────────────────────────────────────────────────
            SyncCard(cardBg, cardBorder) {
                SyncGroupLabel("Device")
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Usb, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                    Text("Device path", color = palette.textSecondary, fontSize = 13.sp, modifier = Modifier.width(120.dp))
                    OutlinedTextField(
                        value = prefs.devicePath,
                        onValueChange = { DesktopPreferences.save(prefs.copy(devicePath = it)) },
                        placeholder = {
                            Text("/media/user/ROCKBOX", fontSize = 13.sp, color = palette.textSecondary.copy(alpha = 0.45f))
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor   = palette.accent,
                            unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.3f),
                            cursorColor          = palette.accent
                        ),
                        textStyle = LocalTextStyle.current.copy(color = palette.textPrimary, fontSize = 13.sp)
                    )
                }
                if (prefs.devicePath.isNotBlank()) {
                    val exists = remember(prefs.devicePath) {
                        java.io.File(prefs.devicePath).let { it.exists() && it.isDirectory }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            if (exists) Icons.Default.CheckCircle else Icons.Default.Error, null,
                            tint = if (exists) Color(0xFF4CAF50) else Color(0xFFE57373),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            if (exists) "Device found" else "Path not found",
                            color = if (exists) Color(0xFF4CAF50) else Color(0xFFE57373),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // ── Folder structure ──────────────────────────────────────────────
            SyncCard(cardBg, cardBorder) {
                SyncGroupLabel("Folder Structure")
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.FolderOpen, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                    Text("Template", color = palette.textSecondary, fontSize = 13.sp, modifier = Modifier.width(120.dp))
                    OutlinedTextField(
                        value = prefs.deviceFolderTemplate,
                        onValueChange = { DesktopPreferences.save(prefs.copy(deviceFolderTemplate = it)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor   = palette.accent,
                            unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.3f),
                            cursorColor          = palette.accent
                        ),
                        textStyle = LocalTextStyle.current.copy(color = palette.textPrimary, fontSize = 13.sp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Variables: {artist}  {album}  {title}  {track}  {track:02d}  {year}",
                    color = palette.textSecondary.copy(alpha = 0.55f), fontSize = 11.sp
                )
                val previewPath = prefs.deviceFolderTemplate
                    .replace("{artist}", "The Cure")
                    .replace("{album}", "Disintegration")
                    .replace("{track:02d}", "01")
                    .replace("{track}", "1")
                    .replace("{title}", "Plainsong")
                    .replace("{year}", "1989")
                    .replace("\\", "/") + ".mp3"
                Spacer(Modifier.height(4.dp))
                Text("Preview: $previewPath", color = palette.accent.copy(alpha = 0.75f), fontSize = 11.sp)
            }

            // ── Conversion ────────────────────────────────────────────────────
            SyncCard(cardBg, cardBorder) {
                SyncGroupLabel("Conversion")
                Spacer(Modifier.height(10.dp))

                val formats = listOf(
                    "original" to "Original (no conversion)",
                    "mp3"      to "MP3",
                    "ogg"      to "OGG Vorbis",
                    "opus"     to "Opus"
                )
                SyncLabelRow("Convert to") {
                    SyncDropdown(
                        options   = formats,
                        selected  = prefs.deviceConvertFormat,
                        onSelect  = { DesktopPreferences.save(prefs.copy(deviceConvertFormat = it)) },
                        isDark    = isDark
                    )
                }

                if (prefs.deviceConvertFormat != "original") {
                    Spacer(Modifier.height(10.dp))
                    val bitrates = listOf(128 to "128 kbps", 192 to "192 kbps", 256 to "256 kbps", 320 to "320 kbps")
                    SyncLabelRow("Bitrate") {
                        SyncDropdown(
                            options  = bitrates,
                            selected = prefs.deviceConvertBitrate,
                            onSelect = { DesktopPreferences.save(prefs.copy(deviceConvertBitrate = it)) },
                            isDark   = isDark
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = prefs.deviceConvertOnlyLossless,
                            onCheckedChange = { DesktopPreferences.save(prefs.copy(deviceConvertOnlyLossless = it)) },
                            colors = CheckboxDefaults.colors(checkedColor = palette.accent)
                        )
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text("Only convert lossless files", color = palette.textPrimary, fontSize = 13.sp)
                            Text(
                                "FLAC/WAV/ALAC → target format; MP3/OGG copied as-is",
                                color = palette.textSecondary.copy(alpha = 0.55f), fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // ── Playlists ─────────────────────────────────────────────────────
            SyncCard(cardBg, cardBorder) {
                SyncGroupLabel("Playlists")
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = prefs.deviceSyncPlaylists,
                        onCheckedChange = { DesktopPreferences.save(prefs.copy(deviceSyncPlaylists = it)) },
                        colors = CheckboxDefaults.colors(checkedColor = palette.accent)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Sync playlists as M3U files", color = palette.textPrimary, fontSize = 13.sp)
                }
                if (prefs.deviceSyncPlaylists) {
                    Text(
                        "Saved to {device}/Playlists/ with relative paths to synced tracks.",
                        color = palette.textSecondary.copy(alpha = 0.55f), fontSize = 11.sp,
                        modifier = Modifier.padding(start = 40.dp)
                    )
                }
            }

            // ── Cover art ─────────────────────────────────────────────────────
            SyncCard(cardBg, cardBorder) {
                SyncGroupLabel("Cover Art")
                Spacer(Modifier.height(8.dp))
                listOf("folder" to "Save as folder.jpg", "none" to "Do not sync cover art").forEach { (value, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected  = prefs.deviceCoverArt == value,
                            onClick   = { DesktopPreferences.save(prefs.copy(deviceCoverArt = value)) },
                            colors    = RadioButtonDefaults.colors(selectedColor = palette.accent)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(label, color = palette.textPrimary, fontSize = 13.sp)
                    }
                }
            }

            Spacer(Modifier.height(80.dp))
        }

        // ── Sticky sync / progress bar ────────────────────────────────────────
        val barBg = if (isDark) palette.surface.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.95f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(8.dp)
                .background(barBg)
                .padding(horizontal = 32.dp, vertical = 16.dp)
        ) {
            when (val p = progress) {
                is SyncProgress.Idle -> {
                    val ready = prefs.devicePath.isNotBlank() && client != null
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when {
                                client == null -> "Not connected to server"
                                !ready         -> "Enter a device path above"
                                else           -> "Ready to sync"
                            },
                            color = palette.textSecondary, fontSize = 13.sp
                        )
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = { client?.let { DeviceSyncEngine.start(MainScope(), it, prefs) } },
                            enabled = ready,
                            colors  = ButtonDefaults.buttonColors(
                                containerColor         = palette.accent,
                                disabledContainerColor = palette.accent.copy(alpha = 0.35f)
                            )
                        ) {
                            Icon(Icons.Default.Sync, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync to Device", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                is SyncProgress.Scanning -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accent)
                        Text("Scanning library… ${p.found} tracks found", color = palette.textSecondary, fontSize = 13.sp)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { DeviceSyncEngine.cancel() }) { Text("Cancel", color = palette.accent) }
                    }
                }

                is SyncProgress.Syncing -> {
                    val pct = if (p.total > 0) p.done.toFloat() / p.total else 0f
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(p.currentTrack, color = palette.textPrimary, fontSize = 13.sp,
                                modifier = Modifier.weight(1f), maxLines = 1)
                            Spacer(Modifier.width(12.dp))
                            Text("${p.done}/${p.total}  ✓${p.synced}  ⤳${p.skipped}  ✗${p.errors}",
                                color = palette.textSecondary, fontSize = 12.sp)
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = { DeviceSyncEngine.cancel() }) { Text("Cancel", color = palette.accent) }
                        }
                        LinearProgressIndicator(
                            progress   = { pct },
                            modifier   = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                            color      = palette.accent,
                            trackColor = palette.accent.copy(alpha = 0.15f)
                        )
                    }
                }

                is SyncProgress.Done -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF4CAF50), modifier = Modifier.size(20.dp))
                        Text("Done — ${p.synced} synced, ${p.skipped} skipped, ${p.errors} errors",
                            color = palette.textPrimary, fontSize = 13.sp)
                        Spacer(Modifier.weight(1f))
                        Button(onClick = { DeviceSyncEngine.cancel() },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                        ) { Text("Dismiss") }
                    }
                }

                is SyncProgress.Failed -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Error, null, tint = Color(0xFFE57373), modifier = Modifier.size(20.dp))
                        Text(p.message, color = Color(0xFFE57373), fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { DeviceSyncEngine.cancel() },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                        ) { Text("Dismiss") }
                    }
                }
            }
        }
    }
}

// ── Private helpers ───────────────────────────────────────────────────────────

@Composable
private fun SyncCard(bg: Color, border: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(0.5.dp, border, RoundedCornerShape(14.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        content = content
    )
}

@Composable
private fun SyncGroupLabel(label: String) {
    val palette = LocalNeiroPalette.current
    Text(label.uppercase(), color = palette.accent.copy(alpha = 0.8f),
        fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
}

@Composable
private fun SyncLabelRow(label: String, content: @Composable RowScope.() -> Unit) {
    val palette = LocalNeiroPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = palette.textSecondary, fontSize = 13.sp, modifier = Modifier.width(120.dp))
        content()
    }
}

@Composable
private fun <T> SyncDropdown(
    options:  List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    isDark:   Boolean
) {
    val palette = LocalNeiroPalette.current
    var expanded by remember { mutableStateOf(false) }
    val label = options.firstOrNull { it.first == selected }?.second ?: selected.toString()
    val bg    = if (isDark) palette.surface.copy(alpha = 0.8f) else Color.White

    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(bg)
                .border(0.5.dp, palette.textSecondary.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication        = null,
                    onClick           = { expanded = true }
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(min = 200.dp),
            verticalAlignment   = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = palette.textPrimary, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.ArrowDropDown, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(
            expanded          = expanded,
            onDismissRequest  = { expanded = false },
            modifier          = Modifier.background(if (isDark) palette.surface else Color.White)
        ) {
            options.forEach { (value, optLabel) ->
                DropdownMenuItem(
                    text        = { Text(optLabel, color = palette.textPrimary, fontSize = 13.sp) },
                    onClick     = { onSelect(value); expanded = false },
                    leadingIcon = if (value == selected) ({
                        Icon(Icons.Default.Check, null, tint = palette.accent, modifier = Modifier.size(16.dp))
                    }) else null
                )
            }
        }
    }
}
