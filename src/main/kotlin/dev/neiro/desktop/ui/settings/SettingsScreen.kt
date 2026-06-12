package dev.neiro.desktop.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NieroDivider
import dev.neiro.desktop.ui.theme.NieroSurface

@Composable
fun SettingsScreen(onDone: () -> Unit) {
    val palette = LocalNeiroPalette.current
    val saved = DesktopPreferences.prefs.collectAsState().value

    var serverUrl by remember { mutableStateOf(saved.serverUrl) }
    var username by remember { mutableStateOf(saved.username) }
    var password by remember { mutableStateOf(saved.password) }
    var showPass by remember { mutableStateOf(false) }
    var lastFmUser by remember { mutableStateOf(saved.lastFmUsername) }
    var bitrateIdx by remember { mutableStateOf(
        listOf(0, 128, 192, 256, 320).indexOf(saved.streamingBitrate).coerceAtLeast(0)
    ) }
    val bitrateOptions = listOf("Original", "320 kbps", "256 kbps", "192 kbps", "128 kbps")
    val bitrateValues = listOf(0, 320, 256, 192, 128)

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

        SettingsGroup("Last.fm") {
            SettingsField("Last.fm Username", lastFmUser, { lastFmUser = it })
        }

        Spacer(Modifier.height(28.dp))

        Button(
            onClick = {
                DesktopPreferences.save(
                    DesktopPreferences.prefs.value.copy(
                        serverUrl = serverUrl.trim(),
                        username = username.trim(),
                        password = password,
                        streamingBitrate = bitrateValues[bitrateIdx],
                        lastFmUsername = lastFmUser.trim()
                    )
                )
                onDone()
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
        ) {
            Text("Save", fontWeight = FontWeight.SemiBold)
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
                .background(NieroSurface)
                .padding(16.dp),
            content = content
        )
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
            unfocusedBorderColor = NieroDivider,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            cursorColor = palette.accent
        ),
        singleLine = true
    )
}
