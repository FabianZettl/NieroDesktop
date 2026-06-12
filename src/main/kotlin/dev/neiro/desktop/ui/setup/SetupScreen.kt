package dev.neiro.desktop.ui.setup

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.data.prefs.DesktopPrefs
import dev.neiro.desktop.util.QrSyncServer
import dev.neiro.desktop.util.SyncState
import dev.neiro.desktop.util.generateQrBitmap
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroSurface
import dev.neiro.desktop.ui.theme.NieroDivider
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(onDone: () -> Unit) {
    val palette = LocalNeiroPalette.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(0) } // 0 = manual, 1 = QR

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(480.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(NieroSurface)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Neiro", color = palette.textPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("Connect to your music server", color = palette.textSecondary, fontSize = 14.sp)
            Spacer(Modifier.height(24.dp))

            // Tab switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.background)
                    .padding(4.dp)
            ) {
                TabButton("Manual Setup", tab == 0, palette.accent) { tab = 0 }
                TabButton("Scan with Neiro App", tab == 1, palette.accent) { tab = 1 }
            }

            Spacer(Modifier.height(24.dp))

            if (tab == 0) {
                ManualSetupForm(onDone = onDone)
            } else {
                QrSetupPanel(onDone = onDone)
            }
        }
    }
}

@Composable
private fun RowScope.TabButton(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val palette = LocalNeiroPalette.current
    val bg = if (selected) accent.copy(alpha = 0.2f) else Color.Transparent
    val fg = if (selected) accent else palette.textSecondary
    Button(
        onClick = onClick,
        modifier = Modifier.weight(1f),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
        elevation = ButtonDefaults.buttonElevation(0.dp)
    ) {
        Text(label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun ManualSetupForm(onDone: () -> Unit) {
    val palette = LocalNeiroPalette.current
    val scope = rememberCoroutineScope()
    val prefs = DesktopPreferences.prefs.collectAsState().value

    var url by remember { mutableStateOf(prefs.serverUrl) }
    var user by remember { mutableStateOf(prefs.username) }
    var pass by remember { mutableStateOf(prefs.password) }
    var showPass by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxWidth()) {
        NieroTextField(value = url, onValueChange = { url = it }, label = "Server URL", placeholder = "https://music.example.com")
        Spacer(Modifier.height(12.dp))
        NieroTextField(value = user, onValueChange = { user = it }, label = "Username")
        Spacer(Modifier.height(12.dp))
        NieroTextField(
            value = pass,
            onValueChange = { pass = it },
            label = "Password",
            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
            trailingAction = { showPass = !showPass },
            trailingLabel = if (showPass) "Hide" else "Show"
        )

        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                scope.launch {
                    testing = true
                    error = null
                    val client = dev.neiro.desktop.data.api.SubsonicClient(url.trim(), user.trim(), pass)
                    if (client.ping()) {
                        DesktopPreferences.save(
                            DesktopPreferences.prefs.value.copy(
                                serverUrl = url.trim(),
                                username = user.trim(),
                                password = pass
                            )
                        )
                        client.close()
                        onDone()
                    } else {
                        client.close()
                        error = "Could not connect. Check your URL and credentials."
                    }
                    testing = false
                }
            },
            enabled = url.isNotBlank() && user.isNotBlank() && pass.isNotBlank() && !testing,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
        ) {
            if (testing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Text("Connect", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun QrSetupPanel(onDone: () -> Unit) {
    val palette = LocalNeiroPalette.current
    val scope = rememberCoroutineScope()
    var server by remember { mutableStateOf<QrSyncServer?>(null) }
    val syncState by remember(server) {
        server?.state ?: kotlinx.coroutines.flow.MutableStateFlow(SyncState.Idle)
    }.collectAsState()

    LaunchedEffect(Unit) {
        val s = QrSyncServer()
        s.start()
        server = s
    }

    DisposableEffect(Unit) {
        onDispose { server?.stop() }
    }

    LaunchedEffect(syncState) {
        if (syncState is SyncState.Received) {
            val payload = (syncState as SyncState.Received).payload
            DesktopPreferences.save(
                DesktopPreferences.prefs.value.copy(
                    serverUrl = payload.serverUrl,
                    username = payload.username,
                    password = payload.password
                )
            )
            onDone()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (syncState) {
            is SyncState.Waiting, is SyncState.Idle -> {
                val qrContent = server?.qrContent() ?: ""
                if (qrContent.isNotBlank()) {
                    val qrBitmap = remember(qrContent) { generateQrBitmap(qrContent, 220) }
                    Box(
                        modifier = Modifier
                            .size(240.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .padding(10.dp)
                    ) {
                        Image(bitmap = qrBitmap, contentDescription = "QR Code", modifier = Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Open Neiro on your phone", color = palette.textPrimary, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("Settings → Connect Desktop → Scan QR", color = palette.textSecondary, fontSize = 13.sp)
                } else {
                    CircularProgressIndicator(color = palette.accent)
                }
            }
            is SyncState.Received -> {
                CircularProgressIndicator(color = palette.accent)
                Text("Connected!", color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
            is SyncState.Error -> {
                Text("Sync failed: ${(syncState as SyncState.Error).msg}", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun NieroTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingAction: (() -> Unit)? = null,
    trailingLabel: String = ""
) {
    val palette = LocalNeiroPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = palette.textSecondary) },
        placeholder = { Text(placeholder, color = palette.textSecondary.copy(alpha = 0.5f)) },
        visualTransformation = visualTransformation,
        trailingIcon = if (trailingAction != null) ({
            TextButton(onClick = trailingAction) {
                Text(trailingLabel, color = palette.accent, fontSize = 12.sp)
            }
        }) else null,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = NieroDivider,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            cursorColor = palette.accent
        ),
        singleLine = true
    )
}
