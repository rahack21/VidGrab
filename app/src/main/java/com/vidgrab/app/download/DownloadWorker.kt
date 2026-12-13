package com.vidgrab.app.download

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.vidgrab.app.Graph
import com.vidgrab.app.data.Status
import com.vidgrab.app.engine.Engine
import com.vidgrab.app.util.cleanError
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Runs each download as a foreground WorkManager job so it keeps going when the
 * app is closed, survives process death and shows a live progress notification.
 */
class DownloadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    companion object {
        const val KEY_ID = "id"
        private val MEDIA_EXT = setOf("mp4", "mkv", "webm", "mov", "m4v", "3gp", "flv", "m4a", "mp3", "opus", "ogg", "aac", "wav")
    }

    private val dao get() = Graph.db.videoDao()

    override suspend fun getForegroundInfo(): ForegroundInfo =
        foregroundInfo(inputData.getString(KEY_ID).orEmpty(), "Preparing download…", 0, true, 0)

    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.failure()
        val item = dao.get(id) ?: return Result.failure()
        if (item.status == Status.PAUSED || item.status == Status.COMPLETED) return Result.success()

        runCatching { setForeground(foregroundInfo(id, item.title, 0, true, 0)) }
        dao.updateStatus(id, Status.DOWNLOADING, null)

        return try {
            Engine.ensureReady(applicationContext)
            val dir = Graph.downloadDir(applicationContext)

            val request = YoutubeDLRequest(item.url).apply {
                addOption("-f", item.formatSelector)
                if (!item.audioOnly) addOption("--merge-output-format", "mp4")
                addOption("-o", "${dir.absolutePath}/$id.%(ext)s")
                // second output template (different flag name so it isn't overwritten)
                addOption("--output", "thumbnail:${dir.absolutePath}/${id}_thumb.%(ext)s")
                addOption("--write-thumbnail")
                addOption("--convert-thumbnails", "jpg")
                addOption("--no-playlist")
                addOption("--no-mtime")
                addOption("--continue")
                addOption("--concurrent-fragments", "4")
                Engine.applyHeaders(this, item.referer, item.cookies, item.userAgent)
            }

            var lastTick = 0L
            var lastPct = -1
            coroutineScope {
                // If WorkManager stops us (pause/cancel/system), kill the yt-dlp process too.
                val watcher = launch {
                    try { awaitCancellation() } finally {
                        runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
                    }
                }
                try {
                    withContext(Dispatchers.IO) {
                        YoutubeDL.getInstance().execute(request, id) { progress, eta, _ ->
                            val pct = progress.toInt().coerceIn(0, 100)
                            val now = SystemClock.elapsedRealtime()
                            if (pct != lastPct && now - lastTick > 700) {
                                lastPct = pct
                                lastTick = now
                                dao.updateProgressBlocking(id, progress.coerceIn(0f, 100f), eta)
                                setForegroundAsync(foregroundInfo(id, item.title, pct, progress < 0f, eta))
                            }
                        }
                    }
                } finally {
                    watcher.cancel()
                }
            }

            val output = findOutput(dir, id) ?: error("Download finished but the file was not found")
            val thumb = File(dir, "${id}_thumb.jpg").takeIf { it.exists() }?.absolutePath
            dao.markCompleted(id, output.absolutePath, thumb, output.length())
            Notifier.completed(applicationContext, id, item.title)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val current = dao.get(id)
            if (current == null || current.status == Status.PAUSED || current.status == Status.CANCELLED) {
                return Result.success() // user paused / cancelled
            }
            val msg = cleanError(e.message)
            dao.updateStatus(id, Status.FAILED, msg)
            Notifier.failed(applicationContext, id, item.title, msg)
            Result.failure()
        }
    }

    private fun findOutput(dir: File, id: String): File? {
        val exact = Regex("^" + Regex.escape(id) + "\\.[A-Za-z0-9]+$")
        return dir.listFiles()
            ?.filter { it.isFile && exact.matches(it.name) && it.extension.lowercase() in MEDIA_EXT }
            ?.maxByOrNull { it.length() }
    }

    private fun foregroundInfo(id: String, title: String, pct: Int, indeterminate: Boolean, eta: Long): ForegroundInfo {
        val n = Notifier.progress(applicationContext, id, title, pct, indeterminate, eta)
        val nid = Notifier.idFor(id)
        return if (Build.VERSION.SDK_INT >= 29) {
            ForegroundInfo(nid, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else ForegroundInfo(nid, n)
    }
}
