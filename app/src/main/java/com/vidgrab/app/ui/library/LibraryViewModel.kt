package com.vidgrab.app.ui.library

import android.app.Application
import android.content.Intent
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vidgrab.app.Graph
import com.vidgrab.app.data.Status
import com.vidgrab.app.data.VideoEntity
import com.vidgrab.app.download.DownloadController
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class LibraryViewModel(private val app: Application) : AndroidViewModel(app) {
    private val all = Graph.db.videoDao().observeAll()

    val active: StateFlow<List<VideoEntity>> = all
        .map { list -> list.filter { it.status != Status.COMPLETED && it.status != Status.CANCELLED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val completed: StateFlow<List<VideoEntity>> = all
        .map { list -> list.filter { it.status == Status.COMPLETED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun pause(id: String) = viewModelScope.launch { DownloadController.pause(app, id) }
    fun resume(id: String) = viewModelScope.launch { DownloadController.resume(app, id) }
    fun cancel(id: String) = viewModelScope.launch { DownloadController.cancel(app, id) }
    fun delete(v: VideoEntity) = viewModelScope.launch { DownloadController.delete(app, v) }

    fun saveToGallery(v: VideoEntity) = viewModelScope.launch {
        val ok = DownloadController.exportToGallery(app, v)
        Toast.makeText(
            app,
            if (ok) "Saved to ${if (v.audioOnly) "Music" else "Movies"}/VidGrab" else "Needs Android 10+ or file missing",
            Toast.LENGTH_SHORT,
        ).show()
    }

    fun share(v: VideoEntity) {
        val file = v.filePath?.let(::File)?.takeIf { it.exists() } ?: return
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.files", file)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "video/*"
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        app.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
