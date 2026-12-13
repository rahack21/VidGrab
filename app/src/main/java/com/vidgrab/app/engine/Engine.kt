package com.vidgrab.app.engine

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Wraps yt-dlp (via youtubedl-android). yt-dlp supports YouTube plus 1000s of
 * other sites (Instagram, Facebook, X, Vimeo, Dailymotion, Reddit, direct MP4/HLS links...).
 */
object Engine {
    private val mutex = Mutex()
    @Volatile private var ready = false

    suspend fun ensureReady(context: Context) {
        if (ready) return
        mutex.withLock {
            if (ready) return
            withContext(Dispatchers.IO) {
                val app = context.applicationContext
                YoutubeDL.getInstance().init(app)
                FFmpeg.getInstance().init(app)
            }
            ready = true
        }
    }

    /** Sites change often (especially YouTube) – updating yt-dlp fixes most failures. */
    suspend fun update(context: Context): String {
        ensureReady(context)
        return withContext(Dispatchers.IO) {
            val status = YoutubeDL.getInstance()
                .updateYoutubeDL(context.applicationContext, YoutubeDL.UpdateChannel._STABLE)
            when (status?.toString()) {
                "ALREADY_UP_TO_DATE" -> "Already up to date"
                "DONE" -> "Updated successfully"
                else -> status?.toString() ?: "Done"
            }
        }
    }

    suspend fun version(context: Context): String {
        ensureReady(context)
        return withContext(Dispatchers.IO) {
            YoutubeDL.getInstance().version(context.applicationContext) ?: "unknown"
        }
    }

    fun applyHeaders(req: YoutubeDLRequest, referer: String?, cookies: String?, userAgent: String?) {
        referer?.takeIf { it.isNotBlank() }?.let { req.addOption("--referer", it) }
        userAgent?.takeIf { it.isNotBlank() }?.let { req.addOption("--user-agent", it) }
        cookies?.takeIf { it.isNotBlank() }?.let { req.addOption("--add-header", "Cookie:$it") }
    }
}
