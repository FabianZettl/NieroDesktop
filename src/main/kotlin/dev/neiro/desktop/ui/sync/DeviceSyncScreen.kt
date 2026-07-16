package dev.neiro.desktop.ui.sync

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.neiro.desktop.AppState
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.data.prefs.DeviceProfile
import dev.neiro.desktop.sync.DeviceSyncEngine
import dev.neiro.desktop.sync.ScrobbleImportEngine
import dev.neiro.desktop.sync.ScrobbleImportProgress
import dev.neiro.desktop.sync.SyncProgress
import dev.neiro.desktop.ui.theme.LocalNeiroDarkMode
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroPalette
import kotlinx.coroutines.MainScope
import java.io.File

@Composable
fun DeviceSyncScreen() {
    val palette  = LocalNeiroPalette.current
    val isDark   = LocalNeiroDarkMode.current
    val prefs    by DesktopPreferences.prefs.collectAsState()
    val progress by DeviceSyncEngine.progress.collectAsState()
    val client   by AppState.client.collectAsState()
    var forceResync by remember { mutableStateOf(false) }

    val activeProfile = prefs.activeDeviceProfile

    var deviceStats by remember { mutableStateOf<dev.neiro.desktop.sync.DeviceStats?>(null) }
    LaunchedEffect(activeProfile?.devicePath, progress is SyncProgress.Done) {
        deviceStats = activeProfile?.devicePath?.takeIf { it.isNotBlank() }
            ?.let { DeviceSyncEngine.computeDeviceStats(File(it)) }
    }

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

            // ── Device profiles ──────────────────────────────────────────────
            SyncCard(cardBg, cardBorder) {
                SyncGroupLabel("Devices")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    prefs.deviceProfiles.forEach { p ->
                        DeviceProfileChip(
                            profile  = p,
                            selected = p.id == prefs.activeDeviceProfileId,
                            onClick  = { DesktopPreferences.setActiveDeviceProfile(p.id) },
                            palette  = palette,
                            isDark   = isDark
                        )
                    }
                    IconButton(onClick = {
                        DesktopPreferences.addDeviceProfile("Device ${prefs.deviceProfiles.size + 1}")
                    }) {
                        Icon(Icons.Default.AddCircle, "Add device", tint = palette.accent, modifier = Modifier.size(28.dp))
                    }
                }

                if (activeProfile == null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Add a device to configure sync settings.",
                        color = palette.textSecondary.copy(alpha = 0.7f), fontSize = 12.sp
                    )
                } else {
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.12f))
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(palette.surface)
                                .border(0.5.dp, cardBorder, CircleShape)
                                .clickable {
                                    pickImageFile()?.let { path ->
                                        DesktopPreferences.updateDeviceProfile(activeProfile.copy(photoPath = path))
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (activeProfile.photoPath != null) {
                                AsyncImage(
                                    model = File(activeProfile.photoPath),
                                    contentDescription = activeProfile.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.PhotoCamera, null, tint = palette.textSecondary.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
                            }
                        }
                        OutlinedTextField(
                            value = activeProfile.name,
                            onValueChange = { DesktopPreferences.updateDeviceProfile(activeProfile.copy(name = it)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor   = palette.accent,
                                unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.3f),
                                cursorColor          = palette.accent
                            ),
                            textStyle = LocalTextStyle.current.copy(color = palette.textPrimary, fontSize = 13.sp)
                        )
                        if (prefs.deviceProfiles.size > 1) {
                            IconButton(onClick = { DesktopPreferences.deleteDeviceProfile(activeProfile.id) }) {
                                Icon(Icons.Default.Delete, "Remove device", tint = Color(0xFFE57373), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (activeProfile == null) return@Column

            // ── Device path ───────────────────────────────────────────────────
            SyncCard(cardBg, cardBorder) {
                SyncGroupLabel("Device")
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Usb, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                    Text("Device path", color = palette.textSecondary, fontSize = 13.sp, modifier = Modifier.width(120.dp))
                    OutlinedTextField(
                        value = activeProfile.devicePath,
                        onValueChange = { DesktopPreferences.updateDeviceProfile(activeProfile.copy(devicePath = it)) },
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
                if (activeProfile.devicePath.isNotBlank()) {
                    val exists = remember(activeProfile.devicePath) {
                        File(activeProfile.devicePath).let { it.exists() && it.isDirectory }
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

            // ── Device stats ──────────────────────────────────────────────────
            deviceStats?.let { stats ->
                SyncCard(cardBg, cardBorder) {
                    SyncGroupLabel("On Device")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        DeviceStatItem("${stats.songCount}", "Songs", palette)
                        DeviceStatItem("${stats.albumCount}", "Albums", palette)
                        DeviceStatItem(formatBytes(stats.libraryBytes), "Library", palette)
                    }
                    Spacer(Modifier.height(14.dp))
                    val usedFraction = if (stats.totalBytes > 0)
                        ((stats.totalBytes - stats.usableBytes).toFloat() / stats.totalBytes).coerceIn(0f, 1f)
                    else 0f
                    LinearProgressIndicator(
                        progress = { usedFraction },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = if (usedFraction > 0.9f) Color(0xFFE57373) else palette.accent,
                        trackColor = palette.textSecondary.copy(alpha = 0.15f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${formatBytes(stats.totalBytes - stats.usableBytes)} used of ${formatBytes(stats.totalBytes)} · ${formatBytes(stats.usableBytes)} free",
                        color = palette.textSecondary, fontSize = 11.sp
                    )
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
                        value = activeProfile.folderTemplate,
                        onValueChange = { DesktopPreferences.updateDeviceProfile(activeProfile.copy(folderTemplate = it)) },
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
                val previewPath = activeProfile.folderTemplate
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
                        selected  = activeProfile.convertFormat,
                        onSelect  = { DesktopPreferences.updateDeviceProfile(activeProfile.copy(convertFormat = it)) },
                        isDark    = isDark
                    )
                }

                if (activeProfile.convertFormat != "original") {
                    Spacer(Modifier.height(10.dp))
                    val bitrates = listOf(128 to "128 kbps", 192 to "192 kbps", 256 to "256 kbps", 320 to "320 kbps")
                    SyncLabelRow("Bitrate") {
                        SyncDropdown(
                            options  = bitrates,
                            selected = activeProfile.convertBitrate,
                            onSelect = { DesktopPreferences.updateDeviceProfile(activeProfile.copy(convertBitrate = it)) },
                            isDark   = isDark
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = activeProfile.convertOnlyLossless,
                            onCheckedChange = { DesktopPreferences.updateDeviceProfile(activeProfile.copy(convertOnlyLossless = it)) },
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

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = forceResync,
                        onCheckedChange = { forceResync = it },
                        colors = CheckboxDefaults.colors(checkedColor = palette.accent)
                    )
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text("Force re-sync all tracks", color = palette.textPrimary, fontSize = 13.sp)
                        Text(
                            "Re-downloads everything with current settings, even if already on the device — use after changing format/bitrate",
                            color = palette.textSecondary.copy(alpha = 0.55f), fontSize = 11.sp
                        )
                    }
                }
            }

            // ── Playlists ─────────────────────────────────────────────────────
            SyncCard(cardBg, cardBorder) {
                SyncGroupLabel("Playlists")
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = activeProfile.syncPlaylists,
                        onCheckedChange = { DesktopPreferences.updateDeviceProfile(activeProfile.copy(syncPlaylists = it)) },
                        colors = CheckboxDefaults.colors(checkedColor = palette.accent)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Sync playlists as M3U files", color = palette.textPrimary, fontSize = 13.sp)
                }
                if (activeProfile.syncPlaylists) {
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
                            selected  = activeProfile.coverArt == value,
                            onClick   = { DesktopPreferences.updateDeviceProfile(activeProfile.copy(coverArt = value)) },
                            colors    = RadioButtonDefaults.colors(selectedColor = palette.accent)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(label, color = palette.textPrimary, fontSize = 13.sp)
                    }
                }
            }

            // ── Rockbox scrobbles ─────────────────────────────────────────────
            SyncCard(cardBg, cardBorder) {
                SyncGroupLabel("Rockbox Scrobbles")
                Spacer(Modifier.height(10.dp))
                Text(
                    "Import plays from Rockbox's .scrobbler.log and send them to Last.fm.",
                    color = palette.textSecondary, fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))

                val guessedLogPath = remember(activeProfile.devicePath) {
                    File(activeProfile.devicePath).parentFile
                        ?.let { File(it, ".scrobbler.log").path }
                        ?: ""
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Article, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                    Text("Log path", color = palette.textSecondary, fontSize = 13.sp, modifier = Modifier.width(120.dp))
                    OutlinedTextField(
                        value = prefs.scrobblerLogPath,
                        onValueChange = { DesktopPreferences.save(prefs.copy(scrobblerLogPath = it)) },
                        placeholder = {
                            Text(
                                guessedLogPath.ifBlank { "/media/user/ROCKBOX/.scrobbler.log" },
                                fontSize = 13.sp, color = palette.textSecondary.copy(alpha = 0.45f)
                            )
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

                if (prefs.scrobblerLogPath.isBlank() && guessedLogPath.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { DesktopPreferences.save(prefs.copy(scrobblerLogPath = guessedLogPath)) }) {
                        Text("Use guessed path: $guessedLogPath", color = palette.accent, fontSize = 12.sp)
                    }
                }

                val effectiveLogPath = prefs.scrobblerLogPath.ifBlank { guessedLogPath }
                val importProgress by ScrobbleImportEngine.progress.collectAsState()

                Spacer(Modifier.height(10.dp))

                when (val ip = importProgress) {
                    is ScrobbleImportProgress.Idle -> {
                        val preview = remember(effectiveLogPath, importProgress) {
                            effectiveLogPath.takeIf { it.isNotBlank() }
                                ?.let { ScrobbleImportEngine.peek(File(it)) }
                        }
                        val lastFmConnected = prefs.lastFmSessionKey.isNotBlank()
                        val logExists = effectiveLogPath.isNotBlank() && File(effectiveLogPath).isFile
                        val canScrobble = lastFmConnected && logExists && (preview?.toSubmit?.isNotEmpty() == true)

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                when {
                                    effectiveLogPath.isBlank() -> "Enter a log path above"
                                    !logExists                 -> "No scrobbler.log found at this path"
                                    !lastFmConnected            -> "Connect Last.fm in Settings first"
                                    preview?.toSubmit?.isEmpty() != false -> "No new plays to scrobble"
                                    else -> "${preview.toSubmit.size} play${if (preview.toSubmit.size == 1) "" else "s"} ready" +
                                        if (preview.skippedCount > 0) " (${preview.skippedCount} skipped)" else ""
                                },
                                color = palette.textSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    ScrobbleImportEngine.start(MainScope(), File(effectiveLogPath), prefs.lastFmSessionKey)
                                },
                                enabled = canScrobble,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor         = palette.accent,
                                    disabledContainerColor = palette.accent.copy(alpha = 0.35f)
                                )
                            ) {
                                Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Scrobble to Last.fm", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                    }

                    is ScrobbleImportProgress.Submitting -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accent)
                            Text("Scrobbling… ${ip.done}/${ip.total}", color = palette.textSecondary, fontSize = 13.sp)
                        }
                    }

                    is ScrobbleImportProgress.Done -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                if (ip.errors == 0) Icons.Default.CheckCircle else Icons.Default.Error,
                                null,
                                tint = if (ip.errors == 0) Color(0xFF4CAF50) else Color(0xFFE57373),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                "Done — ${ip.submitted} scrobbled" +
                                    (if (ip.skipped > 0) ", ${ip.skipped} skipped" else "") +
                                    (if (ip.errors > 0) ", ${ip.errors} failed (log kept for retry)" else ""),
                                color = palette.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { ScrobbleImportEngine.dismiss() }) { Text("Dismiss", color = palette.accent) }
                        }
                    }

                    is ScrobbleImportProgress.Failed -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Error, null, tint = Color(0xFFE57373), modifier = Modifier.size(20.dp))
                            Text(ip.message, color = Color(0xFFE57373), fontSize = 13.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { ScrobbleImportEngine.dismiss() }) { Text("Dismiss", color = palette.accent) }
                        }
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
                    val ready = activeProfile != null && activeProfile.devicePath.isNotBlank() && client != null
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when {
                                client == null    -> "Not connected to server"
                                activeProfile == null -> "Add a device above"
                                !ready             -> "Enter a device path above"
                                else               -> "Ready to sync"
                            },
                            color = palette.textSecondary, fontSize = 13.sp
                        )
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = { val c = client; if (c != null && activeProfile != null) DeviceSyncEngine.start(MainScope(), c, activeProfile, forceResync) },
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

                is SyncProgress.IndexingDevice -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accent)
                        Text("Indexing device… ${p.found} files scanned", color = palette.textSecondary, fontSize = 13.sp)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { DeviceSyncEngine.cancel() }) { Text("Cancel", color = palette.accent) }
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

/** Opens a native file picker restricted to common image types. Returns null if cancelled. */
private fun pickImageFile(): String? {
    val dialog = java.awt.FileDialog(null as java.awt.Frame?, "Choose device photo", java.awt.FileDialog.LOAD)
    dialog.setFilenameFilter { _, name ->
        name.lowercase().let { it.endsWith(".png") || it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".webp") }
    }
    dialog.isVisible = true
    val name = dialog.file ?: return null
    val dir = dialog.directory ?: return null
    return File(dir, name).absolutePath
}

@Composable
private fun DeviceProfileChip(
    profile: DeviceProfile,
    selected: Boolean,
    onClick: () -> Unit,
    palette: NeiroPalette,
    isDark: Boolean
) {
    val bg = if (selected) palette.accent.copy(alpha = 0.15f) else (if (isDark) palette.surface.copy(alpha = 0.5f) else Color.White)
    val border = if (selected) palette.accent else palette.textSecondary.copy(alpha = 0.25f)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier.size(22.dp).clip(CircleShape).background(palette.surface),
            contentAlignment = Alignment.Center
        ) {
            if (profile.photoPath != null) {
                AsyncImage(
                    model = File(profile.photoPath),
                    contentDescription = profile.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Default.Usb, null, tint = palette.textSecondary.copy(alpha = 0.6f), modifier = Modifier.size(12.dp))
            }
        }
        Text(
            profile.name,
            color = if (selected) palette.accent else palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun DeviceStatItem(value: String, label: String, palette: NeiroPalette) {
    Column {
        Text(value, color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, color = palette.textSecondary, fontSize = 11.sp)
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.0f MB".format(bytes / (1L shl 20).toDouble())
    bytes >= 1L shl 10 -> "%.0f KB".format(bytes / (1L shl 10).toDouble())
    else -> "$bytes B"
}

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
