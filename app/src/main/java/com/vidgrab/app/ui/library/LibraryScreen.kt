package com.vidgrab.app.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.vidgrab.app.data.VideoEntity
import com.vidgrab.app.player.PlayerActivity
import com.vidgrab.app.ui.EmptyState
import com.vidgrab.app.ui.Pill
import com.vidgrab.app.ui.theme.Violet
import com.vidgrab.app.util.formatBytes
import com.vidgrab.app.util.formatDuration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(vm: LibraryViewModel) {
    val context = LocalContext.current
    val videos by vm.completed.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<VideoEntity?>(null) }
    val filtered = remember(videos, query) {
        if (query.isBlank()) videos else videos.filter { it.title.contains(query, ignoreCase = true) }
    }
    val totalSize = remember(videos) { videos.sumOf { it.sizeBytes } }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text("Library")
                    if (videos.isNotEmpty()) Text(
                        "${videos.size} items  •  ${formatBytes(totalSize)} offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )

        if (videos.isEmpty()) {
            EmptyState(
                Icons.Rounded.VideoLibrary, "Nothing here yet",
                "Finished downloads appear here and play fully offline.",
                Modifier.padding(top = 60.dp),
            )
        } else {
            LibraryContent(
                videos = filtered,
                query = query,
                onQueryChange = { query = it },
                onPlay = { v -> context.startActivity(PlayerActivity.intent(context, v.id)) },
                onShare = vm::share,
                onSave = { vm.saveToGallery(it) },
                onDelete = { toDelete = it },
            )
        }
    }

    toDelete?.let { v ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete download?") },
            text = { Text("\"${v.title}\" will be removed from this device.") },
            confirmButton = {
                TextButton(onClick = { vm.delete(v); toDelete = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun LibraryContent(
    videos: List<VideoEntity>,
    query: String,
    onQueryChange: (String) -> Unit,
    onPlay: (VideoEntity) -> Unit,
    onShare: (VideoEntity) -> Unit,
    onSave: (VideoEntity) -> Unit,
    onDelete: (VideoEntity) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Search your library") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(videos, key = { it.id }) { v ->
                VideoCard(
                    v,
                    onPlay = { onPlay(v) },
                    onShare = { onShare(v) },
                    onSave = { onSave(v) },
                    onDelete = { onDelete(v) },
                )
            }
        }
    }
}

@Composable
private fun VideoCard(
    v: VideoEntity,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onPlay)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AsyncImage(v.thumbModel(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(
                Modifier.align(Alignment.Center).size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (v.audioOnly) Icons.Rounded.MusicNote else Icons.Rounded.PlayArrow, "Play", tint = Color.White)
            }
            if (v.durationSec > 0) Pill(formatDuration(v.durationSec), Modifier.align(Alignment.BottomEnd).padding(6.dp))
            if (v.lastPositionMs > 0 && v.durationSec > 0) {
                val frac = (v.lastPositionMs / 1000f / v.durationSec).coerceIn(0f, 1f)
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(frac).height(3.dp).background(Violet))
            }
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(v.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "${v.formatLabel}  •  ${formatBytes(v.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.MoreVert, "More", Modifier.size(20.dp))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Play") }, leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                        onClick = { menu = false; onPlay() })
                    DropdownMenuItem(text = { Text("Share") }, leadingIcon = { Icon(Icons.Rounded.Share, null) },
                        onClick = { menu = false; onShare() })
                    DropdownMenuItem(text = { Text("Save to gallery") }, leadingIcon = { Icon(Icons.Rounded.SaveAlt, null) },
                        onClick = { menu = false; onSave() })
                    DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                        onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}
