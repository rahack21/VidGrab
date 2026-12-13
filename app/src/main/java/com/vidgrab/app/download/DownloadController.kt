package com.vidgrab.app.download

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationManagerCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.vidgrab.app.Graph
import com.vidgrab.app.data.Status
import com.vidgrab.app.data.VideoEntity
import com.vidgrab.app.engine.MediaInfo
import com.vidgrab.app.engine.QualityOption
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

object DownloadController {
    private const val TAG = "vidgrab_download"
    private val dao get() = Graph.db.videoDao()
    private fun workName(id: String) = "download_$id"

    suspend fun start(ctx: Context, info: MediaInfo, opt: QualityOption): String {
        val id = UUID.randomUUID().toString()
        dao.upsert(
            VideoEntity(
                id = id, url = info.url, title = info.title, thumbnailUrl = info.thumbnail,
                uploader = info.uploader, durationSec = info.durationSec,
                formatLabel = opt.label, formatSelector = opt.selector, audioOnly = opt.audioOnly,
                referer = info.referer, cookies = info.cookies, userAgent = info.userAgent,
            )
        )
        enqueue(ctx, id)
        return id
    }

    fun enqueue(ctx: Context, id: String) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (Graph.prefs.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_ID to id))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(workName(id), ExistingWorkPolicy.REPLACE, request)
    }

    /** Pause = stop the process; yt-dlp resumes from the .part file later. */
    suspend fun pause(ctx: Context, id: String) {
        dao.updateStatus(id, Status.PAUSED, null)
        stopWork(ctx, id)
    }

    suspend fun resume(ctx: Context, id: String) {
        dao.updateStatus(id, Status.QUEUED, null)
        enqueue(ctx, id)
    }

    suspend fun cancel(ctx: Context, id: String) {
        dao.updateStatus(id, Status.CANCELLED, null)
        stopWork(ctx, id)
        withContext(Dispatchers.IO) { deleteFiles(ctx, id) }
        dao.delete(id)
    }

    suspend fun delete(ctx: Context, video: VideoEntity) {
        stopWork(ctx, video.id)
        withContext(Dispatchers.IO) {
            video.filePath?.let { File(it).delete() }
            deleteFiles(ctx, video.id)
        }
        dao.delete(video.id)
    }

    /** Copy a finished file to the public Movies/VidGrab (or Music/VidGrab) folder. */
    suspend fun exportToGallery(ctx: Context, video: VideoEntity): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 29) return@withContext false
        val file = video.filePath?.let(::File)?.takeIf { it.exists() } ?: return@withContext false
        val resolver = ctx.contentResolver
        val ext = file.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: if (video.audioOnly) "audio/mp4" else "video/mp4"
        val collection = if (video.audioOnly)
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val safeName = video.title.replace(Regex("""[\\/:*?"<>|]"""), "_").take(120)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$safeName.$ext")
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                (if (video.audioOnly) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES) + "/VidGrab"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return@withContext false
        runCatching {
            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }.onFailure { resolver.delete(uri, null, null) }.isSuccess
    }

    private fun stopWork(ctx: Context, id: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
        WorkManager.getInstance(ctx).cancelUniqueWork(workName(id))
        NotificationManagerCompat.from(ctx).cancel(Notifier.idFor(id))
    }

    private fun deleteFiles(ctx: Context, id: String) {
        Graph.downloadDir(ctx).listFiles()?.filter { it.name.startsWith(id) }?.forEach { it.delete() }
    }
}
