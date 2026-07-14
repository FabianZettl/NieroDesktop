package dev.neiro.desktop.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neiro.desktop.AppState
import dev.neiro.desktop.connect.NeiroConnectServer
import dev.neiro.desktop.data.api.LastFmClient
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroDivider
import dev.neiro.desktop.ui.theme.NeiroSurface
import dev.neiro.desktop.util.generateQrBitmap
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.net.NetworkInterface

@Composable
fun SettingsScreen(onDone: () -> Unit) {
    val palette = LocalNeiroPalette.current
    val saved = DesktopPreferences.prefs.collectAsState().value
    val scope = rememberCoroutineScope()

    var serverUrl by remember { mutableStateOf(saved.serverUrl) }
    var username by remember { mutableStateOf(saved.username) }
    var password by remember { mutableStateOf(saved.password) }
    var showPass by remember { mutableStateOf(false) }

    // Last.fm — web auth flow
    var lfmSessionKey by remember { mutableStateOf(saved.lastFmSessionKey) }
    var lfmUsername by remember { mutableStateOf(saved.lastFmUsername) }
    var lfmToken by remember { mutableStateOf<String?>(null) }  // pending token
    var lfmConnecting by remember { mutableStateOf(false) }
    var lfmError by remember { mutableStateOf<String?>(null) }
    var lastFmUser by remember { mutableStateOf(saved.lastFmUsername) }
    var bitrateIdx by remember { mutableStateOf(
        listOf(0, 128, 192, 256, 320).indexOf(saved.streamingBitrate).coerceAtLeast(0)
    ) }
    val bitrateOptions = listOf("Original", "320 kbps", "256 kbps", "192 kbps", "128 kbps")
    val bitrateValues = listOf(0, 320, 256, 192, 128)

    // Neiro Connect
    var connectEnabled by remember { mutableStateOf(saved.connectEnabled) }
    var connectPort by remember { mutableStateOf(saved.connectPort.toString()) }
    val connectedClients by NeiroConnectServer.connectedClients.collectAsState()
    val connectToken = remember { DesktopPreferences.ensureConnectToken() }
    val localIp = remember {
        runCatching {
            val virtual = listOf("waydroid", "docker", "virbr", "veth", "br-", "vmnet", "vboxnet", "tun", "tap", "tailscale", "wg")
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && !it.isVirtual && virtual.none { p -> it.name.startsWith(p) } }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .filter { !it.isLoopbackAddress }
                .map { it.hostAddress ?: "" }
                .filter { it.isNotBlank() }
                .let { list ->
                    list.firstOrNull { it.startsWith("192.168.") }
                        ?: list.firstOrNull { it.startsWith("10.") }
                        ?: list.firstOrNull()
                        ?: "127.0.0.1"
                }
        }.getOrElse { "127.0.0.1" }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 28.dp)
    ) {
        Text("Settings", color = palette.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))

        SettingsGroup("Server") {
            SettingsField("Server URL", serverUrl, { serverUrl = it }, placeholder = "https://music.example.com")
            Spacer(Modifier.height(12.dp))
            SettingsField("Username", username, { username = it })
            Spacer(Modifier.height(12.dp))
            SettingsField(
                label = "Password",
                value = password,
                onValueChange = { password = it },
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingAction = { showPass = !showPass },
                trailingLabel = if (showPass) "Hide" else "Show"
            )
        }

        Spacer(Modifier.height(20.dp))

        SettingsGroup("Streaming Quality") {
            bitrateOptions.forEachIndexed { i, label ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    RadioButton(
                        selected = bitrateIdx == i,
                        onClick = { bitrateIdx = i },
                        colors = RadioButtonDefaults.colors(selectedColor = palette.accent)
                    )
                    Text(label, color = palette.textPrimary, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        SettingsGroup("Appearance") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Dark Mode", color = palette.textPrimary, fontSize = 14.sp,
                        fontWeight = FontWeight.Medium)
                    Text("Use dark background", color = palette.textSecondary, fontSize = 12.sp)
                }
                Switch(
                    checked = saved.isDarkMode,
                    onCheckedChange = {
                        DesktopPreferences.save(DesktopPreferences.prefs.value.copy(isDarkMode = it))
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.accent,
                        checkedTrackColor = palette.accent.copy(alpha = 0.4f))
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = NeiroDivider.copy(alpha = 0.3f), thickness = 0.5.dp)
            Spacer(Modifier.height(16.dp))

            Text("Akzentfarbe", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(
                "Aus dem Album-Cover ziehen oder eine feste Farbe wählen",
                color = palette.textSecondary, fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentModeChip(
                    label = "Album-Cover",
                    selected = saved.accentColorMode == "dynamic",
                    palette = palette,
                    onClick = {
                        DesktopPreferences.save(DesktopPreferences.prefs.value.copy(accentColorMode = "dynamic"))
                    }
                )
                AccentModeChip(
                    label = "Eigene Farbe",
                    selected = saved.accentColorMode == "static",
                    palette = palette,
                    onClick = {
                        DesktopPreferences.save(DesktopPreferences.prefs.value.copy(accentColorMode = "static"))
                    }
                )
            }

            if (saved.accentColorMode == "static") {
                Spacer(Modifier.height(14.dp))
                AccentColorPicker(
                    selectedColor = saved.customAccentColor,
                    onColorSelected = {
                        DesktopPreferences.save(DesktopPreferences.prefs.value.copy(customAccentColor = it))
                    },
                    palette = palette
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        SettingsGroup("Neiro Connect") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Enable Neiro Connect", color = palette.textPrimary, fontSize = 14.sp,
                        fontWeight = FontWeight.Medium)
                    Text(
                        if (connectEnabled) "Mobile remote control active"
                        else "Control desktop playback from mobile",
                        color = palette.textSecondary, fontSize = 12.sp
                    )
                }
                Switch(
                    checked = connectEnabled,
                    onCheckedChange = { connectEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.accent,
                        checkedTrackColor = palette.accent.copy(alpha = 0.4f)
                    )
                )
            }

            if (connectEnabled) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = connectPort,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 5) connectPort = it },
                    label = { Text("Port", color = palette.textSecondary, fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.3f),
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.accent
                    )
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Local IP", color = palette.textSecondary, fontSize = 11.sp)
                        Text("$localIp:${connectPort.ifBlank { "7373" }}",
                            color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Token", color = palette.textSecondary, fontSize = 11.sp)
                        Text(connectToken.take(8) + "…",
                            color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.height(16.dp))

                // ── QR Code — startet QrSyncServer für einmalige Kopplung ─────
                var syncServer by remember { mutableStateOf<dev.neiro.desktop.util.QrSyncServer?>(null) }
                var syncQrContent by remember { mutableStateOf<String?>(null) }
                var syncSuccess by remember { mutableStateOf(false) }

                // Observe sync state
                val syncState by (syncServer?.state ?: kotlinx.coroutines.flow.MutableStateFlow(dev.neiro.desktop.util.SyncState.Idle)).collectAsState()
                LaunchedEffect(syncState) {
                    if (syncState is dev.neiro.desktop.util.SyncState.Received) {
                        syncSuccess = true
                        syncServer?.stop()
                        syncServer = null
                        syncQrContent = null
                    }
                }
                DisposableEffect(Unit) {
                    onDispose { syncServer?.stop() }
                }

                if (syncSuccess) {
                    Text("Gerät erfolgreich verbunden!", color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { syncSuccess = false }) {
                        Text("Erneut koppeln", color = palette.textSecondary, fontSize = 12.sp)
                    }
                } else if (syncQrContent != null) {
                    Text(
                        "QR-Code in der Neiro-App scannen",
                        color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium
                    )
                    Text(
                        "Einstellungen → Mit Desktop verbinden → QR scannen",
                        color = palette.textSecondary, fontSize = 11.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    val qrBitmap = remember(syncQrContent) {
                        runCatching { generateQrBitmap(syncQrContent!!, size = 200) }.getOrNull()
                    }
                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .padding(12.dp)
                        ) {
                            Image(
                                bitmap = qrBitmap,
                                contentDescription = "Neiro Connect QR Code",
                                modifier = Modifier.size(200.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = {
                        syncServer?.stop(); syncServer = null; syncQrContent = null
                    }) { Text("Abbrechen", color = palette.textSecondary, fontSize = 12.sp) }
                } else {
                    Button(
                        onClick = {
                            val srv = dev.neiro.desktop.util.QrSyncServer()
                            srv.start()
                            syncServer = srv
                            syncQrContent = srv.qrContent()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Android-Gerät koppeln")
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Öffnet QR-Code zum Scannen in der Neiro-App",
                        color = palette.textSecondary, fontSize = 11.sp
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(if (connectedClients > 0) palette.accent else palette.textSecondary.copy(alpha = 0.4f))
                        )
                        Text(
                            if (connectedClients == 0) "Kein Gerät verbunden"
                            else "$connectedClients Gerät${if (connectedClients == 1) "" else "e"} verbunden",
                            color = palette.textPrimary, fontSize = 13.sp
                        )
                    }
                    TextButton(onClick = {
                        scope.launch { AppState.restartConnect(scope) }
                    }) { Text("Neustart", color = palette.accent, fontSize = 12.sp) }
                }

                Spacer(Modifier.height(12.dp))
                var pushResult by remember { mutableStateOf<String?>(null) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        enabled = connectedClients > 0,
                        onClick = {
                            scope.launch {
                                val json = DesktopPreferences.prefs.value.homeSectionsJson
                                val ok = dev.neiro.desktop.connect.NeiroConnectServer.pushHomeLayout(json)
                                pushResult = if (ok) "Home-Layout gesendet" else "Fehlgeschlagen"
                                kotlinx.coroutines.delay(3000)
                                pushResult = null
                            }
                        }
                    ) {
                        Text(
                            "Home-Layout an Handy senden",
                            color = if (connectedClients > 0) palette.accent else palette.textSecondary.copy(alpha = 0.4f),
                            fontSize = 12.sp
                        )
                    }
                    pushResult?.let {
                        Text(it, color = palette.textSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        SettingsGroup("Last.fm") {
            when {
                lfmSessionKey.isNotBlank() -> {
                    // Connected state
                    Row(Modifier.fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Connected as $lfmUsername",
                                color = palette.textPrimary, fontSize = 14.sp,
                                fontWeight = FontWeight.Medium)
                            Text("Session active", color = palette.accent, fontSize = 12.sp)
                        }
                        TextButton(onClick = {
                            lfmSessionKey = ""; lfmUsername = ""; lfmToken = null
                            DesktopPreferences.save(
                                DesktopPreferences.prefs.value.copy(lastFmUsername = "", lastFmSessionKey = "")
                            )
                        }) { Text("Disconnect", color = MaterialTheme.colorScheme.error) }
                    }
                }

                lfmToken != null -> {
                    // Step 2: user needs to authorize in browser, then come back
                    Text(
                        "A browser window has opened. Log in to Last.fm and authorize Neiro, then click the button below.",
                        color = palette.textSecondary, fontSize = 13.sp
                    )
                    if (lfmError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(lfmError!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    lfmConnecting = true; lfmError = null
                                    val client = LastFmClient()
                                    val result = client.getSession(lfmToken!!)
                                    client.close()
                                    if (result != null) {
                                        lfmUsername = result.first
                                        lfmSessionKey = result.second
                                        lfmToken = null
                                        DesktopPreferences.save(
                                            DesktopPreferences.prefs.value.copy(
                                                lastFmUsername = result.first,
                                                lastFmSessionKey = result.second
                                            )
                                        )
                                    } else {
                                        lfmError = "Not authorized yet — authorize on Last.fm first, then try again"
                                    }
                                    lfmConnecting = false
                                }
                            },
                            enabled = !lfmConnecting,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (lfmConnecting) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.textPrimary)
                            else Text("I've authorized — connect", color = palette.textPrimary)
                        }
                        OutlinedButton(onClick = { lfmToken = null; lfmError = null }) {
                            Text("Cancel")
                        }
                    }
                }

                else -> {
                    // Step 1: start auth
                    Text(
                        "Connect your Last.fm account to see play counts, top tracks, and loved songs.",
                        color = palette.textSecondary, fontSize = 13.sp
                    )
                    if (lfmError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(lfmError!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                lfmConnecting = true; lfmError = null
                                val client = LastFmClient()
                                val token = client.getAuthToken()
                                client.close()
                                if (token != null) {
                                    lfmToken = token
                                    val url = LastFmClient().authUrl(token)
                                    runCatching {
                                        java.awt.Desktop.getDesktop().browse(java.net.URI(url))
                                    }.onFailure {
                                        lfmError = "Could not open browser. Visit: $url"
                                    }
                                } else {
                                    lfmError = "Could not reach Last.fm — check your internet connection"
                                }
                                lfmConnecting = false
                            }
                        },
                        enabled = !lfmConnecting,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                    ) {
                        if (lfmConnecting) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.textPrimary)
                        else Text("Connect Last.fm", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))

        Button(
            onClick = {
                val port = connectPort.toIntOrNull()?.coerceIn(1024, 65535) ?: 7373
                DesktopPreferences.save(
                    DesktopPreferences.prefs.value.copy(
                        serverUrl = serverUrl.trim(),
                        username = username.trim(),
                        password = password,
                        streamingBitrate = bitrateValues[bitrateIdx],
                        connectEnabled = connectEnabled,
                        connectPort = port
                    )
                )
                AppState.restartConnect(scope)
                onDone()
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
        ) {
            Text("Save", fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(12.dp))

        OutlinedButton(
            onClick = {
                DesktopPreferences.save(dev.neiro.desktop.data.prefs.DesktopPrefs())
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error)
        ) {
            Text("Disconnect & Re-Sync", fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalNeiroPalette.current
    Column {
        Text(title, color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surface)
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
private fun AccentModeChip(
    label: String,
    selected: Boolean,
    palette: dev.neiro.desktop.ui.theme.NeiroPalette,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) palette.accent.copy(alpha = 0.15f) else palette.textPrimary.copy(alpha = 0.06f))
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) palette.accent else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            color = if (selected) palette.accent else palette.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

private val accentPresets = listOf(
    0xFFE5484DL, // red (default)
    0xFFF76B15L, // orange
    0xFFFFC53DL, // yellow
    0xFF30A46CL, // green
    0xFF12A594L, // teal
    0xFF0091FFL, // blue
    0xFF6E56CFL, // indigo
    0xFFAB4ABAL, // purple
    0xFFE93D82L  // pink
)

@Composable
private fun AccentColorPicker(
    selectedColor: Long,
    onColorSelected: (Long) -> Unit,
    palette: dev.neiro.desktop.ui.theme.NeiroPalette
) {
    var hexInput by remember(selectedColor) {
        mutableStateOf("%06X".format(selectedColor and 0xFFFFFF))
    }
    var hexError by remember { mutableStateOf(false) }

    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            accentPresets.forEach { c ->
                val isSelected = c == selectedColor
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(c))
                        .border(
                            width = if (isSelected) 2.dp else 0.dp,
                            color = palette.textPrimary,
                            shape = CircleShape
                        )
                        .clickable { onColorSelected(c) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(selectedColor))
                    .border(1.dp, palette.textSecondary.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            )
            Spacer(Modifier.width(10.dp))
            OutlinedTextField(
                value = hexInput,
                onValueChange = { input ->
                    val cleaned = input.removePrefix("#").take(6).filter { it.isDigit() || it.uppercaseChar() in 'A'..'F' }
                    hexInput = cleaned.uppercase()
                    val parsed = if (cleaned.length == 6) cleaned.toLongOrNull(16) else null
                    if (parsed != null) {
                        hexError = false
                        onColorSelected(0xFF000000L or parsed)
                    } else {
                        hexError = cleaned.isNotEmpty()
                    }
                },
                label = { Text("Hex", color = palette.textSecondary, fontSize = 12.sp) },
                prefix = { Text("#", color = palette.textSecondary) },
                isError = hexError,
                singleLine = true,
                modifier = Modifier.width(150.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.3f),
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accent
                )
            )
        }
    }
}

@Composable
private fun SettingsField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingAction: (() -> Unit)? = null,
    trailingLabel: String = ""
) {
    val palette = LocalNeiroPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = palette.textSecondary, fontSize = 12.sp) },
        placeholder = { Text(placeholder, color = palette.textSecondary.copy(alpha = 0.4f)) },
        visualTransformation = visualTransformation,
        trailingIcon = if (trailingAction != null) ({
            TextButton(onClick = trailingAction) {
                Text(trailingLabel, color = palette.accent, fontSize = 12.sp)
            }
        }) else null,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.3f),
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            cursorColor = palette.accent
        ),
        singleLine = true
    )
}
