package com.vidgrab.app.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.vidgrab.app.Graph
import com.vidgrab.app.engine.Engine
import com.vidgrab.app.util.cleanError
import com.vidgrab.app.util.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var wifiOnly by remember { mutableStateOf(Graph.prefs.wifiOnly) }
    var bgPlay by remember { mutableStateOf(Graph.prefs.backgroundPlay) }
    var version by remember { mutableStateOf("Loading…") }
    var updating by remember { mutableStateOf(false) }
    var updateMsg by remember { mutableStateOf<String?>(null) }
    var storage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        version = runCatching { Engine.version(context) }.getOrElse { "Unavailable" }
        storage = withContext(Dispatchers.IO) {
            formatBytes(Graph.downloadDir(context).walkTopDown().filter { it.isFile }.sumOf { it.length() })
        }.ifEmpty { "0 B" }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Settings") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section("Downloads") {
                ToggleRow(Icons.Rounded.Wifi, "Wi-Fi only", "Wait for Wi-Fi before downloading", wifiOnly) {
                    wifiOnly = it; Graph.prefs.wifiOnly = it
                }
                InfoRow(Icons.Rounded.Folder, "Storage used", storage)
            }
            Section("Player") {
                ToggleRow(Icons.Rounded.Headphones, "Background playback", "Keep playing when you leave the player", bgPlay) {
                    bgPlay = it; Graph.prefs.backgroundPlay = it
                }
            }
            Section("Download engine") {
                InfoRow(Icons.Rounded.Memory, "yt-dlp version", version)
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Sites like YouTube change often. If downloads start failing, update the engine.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            updating = true; updateMsg = null
                            scope.launch {
                                updateMsg = runCatching { Engine.update(context) }.getOrElse { cleanError(it.message) }
                                version = runCatching { Engine.version(context) }.getOrElse { version }
                                updating = false
                            }
                        },
                        enabled = !updating,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        if (updating) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Rounded.SystemUpdate, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (updating) "Updating…" else "Update engine")
                    }
                    updateMsg?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Section("About") {
                Text(
                    "VidGrab 1.0 • Download only content you own or have permission to save. " +
                        "Respect creators and each platform's terms of service.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(
            title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
        )
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(content = content)
        }
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, null) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, value: String) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(value) },
        leadingContent = { Icon(icon, null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
