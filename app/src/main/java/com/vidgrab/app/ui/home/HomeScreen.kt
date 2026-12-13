package com.vidgrab.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.vidgrab.app.engine.MediaInfo
import com.vidgrab.app.engine.QualityOption
import com.vidgrab.app.ui.GradientButton
import com.vidgrab.app.ui.Pill
import com.vidgrab.app.ui.theme.BrandGradient
import com.vidgrab.app.ui.theme.Violet
import com.vidgrab.app.util.formatBytes
import com.vidgrab.app.util.formatDuration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: HomeViewModel, onOpenSettings: () -> Unit, onQueued: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(BrandGradient),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.width(10.dp))
                    Text("VidGrab", style = MaterialTheme.typography.titleLarge)
                }
            },
            actions = { IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Settings, "Settings") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            // ---- Hero input card ----
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(BrandGradient).padding(20.dp)
            ) {
                Text("Download videos\nfrom anywhere", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Spacer(Modifier.height(6.dp))
                Text(
                    "YouTube, Instagram, Facebook, X, Vimeo & 1000+ sites",
                    style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(18.dp))
                TextField(
                    value = vm.url,
                    onValueChange = vm::onUrlChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Paste video link here") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    leadingIcon = { Icon(Icons.Rounded.Link, null) },
                    trailingIcon = {
                        if (vm.url.isNotEmpty()) {
                            IconButton(onClick = vm::clear) { Icon(Icons.Rounded.Close, "Clear") }
                        } else {
                            IconButton(onClick = { clipboard.getText()?.text?.let(vm::onUrlChange) }) {
                                Icon(Icons.Rounded.ContentPaste, "Paste")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { focus.clearFocus(); vm.fetch() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.White.copy(alpha = 0.20f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.14f),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = Color.White,
                        focusedPlaceholderColor = Color.White.copy(alpha = 0.7f),
                        unfocusedPlaceholderColor = Color.White.copy(alpha = 0.7f),
                        focusedLeadingIconColor = Color.White,
                        unfocusedLeadingIconColor = Color.White,
                        focusedTrailingIconColor = Color.White,
                        unfocusedTrailingIconColor = Color.White,
                    ),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { focus.clearFocus(); vm.fetch() },
                    enabled = vm.url.isNotBlank() && vm.state !is HomeState.Loading,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White, contentColor = Violet,
                        disabledContainerColor = Color.White.copy(alpha = 0.45f),
                        disabledContentColor = Violet.copy(alpha = 0.6f),
                    ),
                ) {
                    Icon(Icons.Rounded.Search, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Fetch video", style = MaterialTheme.typography.titleSmall)
                }
            }

            Spacer(Modifier.height(20.dp))

            AnimatedContent(
                targetState = vm.state,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                contentKey = { it::class },
                label = "home",
            ) { state ->
                when (state) {
                    HomeState.Idle -> FeatureTiles()
                    HomeState.Loading -> LoadingCard()
                    is HomeState.Error -> ErrorCard(state.message, vm::retry)
                    is HomeState.Ready -> ResultCard(
                        info = state.info,
                        selected = vm.selected,
                        onSelect = { vm.selected = it },
                        onDownload = { vm.download(onQueued) },
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LoadingCard() {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Analyzing link…", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Finding available qualities", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(10.dp))
                Text("Couldn't fetch this video", style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(8.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                "Tip: update the engine in Settings if a site recently changed.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onRetry, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Rounded.Refresh, null); Spacer(Modifier.width(6.dp)); Text("Try again")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultCard(
    info: MediaInfo,
    selected: QualityOption?,
    onSelect: (QualityOption) -> Unit,
    onDownload: () -> Unit,
) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
                AsyncImage(
                    model = info.thumbnail, contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                )
                if (info.durationSec > 0) Pill(formatDuration(info.durationSec), Modifier.align(Alignment.BottomEnd).padding(10.dp))
                if (info.isYouTube) Pill("YouTube", Modifier.align(Alignment.TopStart).padding(10.dp))
            }
            Column(Modifier.padding(18.dp)) {
                Text(info.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                info.uploader?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(16.dp))
                Text("Choose quality", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    info.options.forEach { opt ->
                        val size = formatBytes(opt.sizeBytes)
                        FilterChip(
                            selected = opt == selected,
                            onClick = { onSelect(opt) },
                            label = { Text(if (size.isEmpty()) opt.label else "${opt.label} · $size") },
                            leadingIcon = {
                                Icon(
                                    if (opt.audioOnly) Icons.Rounded.MusicNote else Icons.Rounded.Movie,
                                    null, Modifier.size(18.dp),
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                GradientButton(
                    text = "Download ${selected?.label ?: ""}".trim(),
                    icon = Icons.Rounded.Download,
                    onClick = onDownload,
                    enabled = selected != null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun FeatureTiles() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Why VidGrab", style = MaterialTheme.typography.titleMedium)
        Feature(Icons.Rounded.CloudDownload, "Background downloads", "Keep downloading even when the app is closed, with live progress in notifications.")
        Feature(Icons.Rounded.OfflinePin, "Watch offline", "Built-in player with speed control, resume and background audio.")
        Feature(Icons.Rounded.Share, "Share to download", "In YouTube or any app, tap Share → VidGrab.")
        Feature(Icons.Rounded.Explore, "Built-in browser", "Browse any site — VidGrab detects playable videos automatically.")
    }
}

@Composable
private fun Feature(icon: ImageVector, title: String, body: String) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
