package com.vidgrab.app.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.vidgrab.app.data.Status
import com.vidgrab.app.data.VideoEntity
import com.vidgrab.app.ui.EmptyState
import com.vidgrab.app.ui.library.LibraryViewModel
import com.vidgrab.app.util.formatEta

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(vm: LibraryViewModel) {
    val items by vm.active.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Downloads") },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
        if (items.isEmpty()) {
            EmptyState(
                Icons.Rounded.CloudDownload, "No active downloads",
                "Paste a link on Home or use the Browser to start downloading.",
                Modifier.padding(top = 60.dp),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = { it.id }) { v ->
                    DownloadItem(
                        v,
                        onPause = { vm.pause(v.id) },
                        onResume = { vm.resume(v.id) },
                        onCancel = { vm.cancel(v.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadItem(
    v: VideoEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val (statusText, statusColor) = when (v.status) {
        Status.DOWNLOADING ->
            (if (v.progress > 0f) "${v.progress.toInt()}%  •  ${formatEta(v.etaSec)} left" else "Starting…") to colors.primary
        Status.QUEUED -> "Waiting for network…" to colors.onSurfaceVariant
        Status.PAUSED -> "Paused at ${v.progress.toInt()}%" to colors.onSurfaceVariant
        Status.FAILED -> (v.error ?: "Failed") to colors.error
        else -> v.status to colors.onSurfaceVariant
    }

    Surface(modifier, shape = RoundedCornerShape(20.dp), color = colors.surfaceContainer) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(112.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp)).background(Color.Black)) {
                    AsyncImage(v.thumbModel(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(v.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            v.formatLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onPrimaryContainer,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(colors.primaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(statusText, style = MaterialTheme.typography.bodySmall, color = statusColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (v.status != Status.FAILED) {
                Spacer(Modifier.height(12.dp))
                val barMod = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                if (v.status == Status.QUEUED || (v.status == Status.DOWNLOADING && v.progress <= 0f)) {
                    LinearProgressIndicator(barMod, strokeCap = StrokeCap.Round)
                } else {
                    LinearProgressIndicator(
                        progress = { v.progress / 100f }, modifier = barMod, strokeCap = StrokeCap.Round,
                        color = if (v.status == Status.PAUSED) colors.onSurfaceVariant else colors.primary,
                        gapSize = 0.dp, drawStopIndicator = {},
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                when (v.status) {
                    Status.DOWNLOADING, Status.QUEUED -> TextButton(onClick = onPause) {
                        Icon(Icons.Rounded.Pause, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Pause")
                    }
                    Status.PAUSED -> TextButton(onClick = onResume) {
                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Resume")
                    }
                    Status.FAILED -> TextButton(onClick = onResume) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Retry")
                    }
                }
                TextButton(onClick = onCancel, colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)) {
                    Icon(Icons.Rounded.Close, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp))
                    Text(if (v.status == Status.FAILED) "Remove" else "Cancel")
                }
            }
        }
    }
}
