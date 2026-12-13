package com.vidgrab.app.engine

import android.content.Context
import com.vidgrab.app.util.isYouTube
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class QualityOption(
    val label: String,
    val selector: String,
    val audioOnly: Boolean,
    val sizeBytes: Long,
)

data class MediaInfo(
    val url: String,
    val title: String,
    val thumbnail: String?,
    val uploader: String?,
    val durationSec: Long,
    val options: List<QualityOption>,
    val referer: String?,
    val cookies: String?,
    val userAgent: String?,
    val isYouTube: Boolean,
)

object VideoInfoFetcher {

    suspend fun fetch(
        context: Context,
        url: String,
        referer: String? = null,
        cookies: String? = null,
        userAgent: String? = null,
    ): MediaInfo {
        Engine.ensureReady(context)
        val json = withContext(Dispatchers.IO) {
            val req = YoutubeDLRequest(url).apply {
                addOption("--dump-single-json")
                addOption("--no-playlist")
                addOption("--no-warnings")
                Engine.applyHeaders(this, referer, cookies, userAgent)
            }
            YoutubeDL.getInstance().execute(req).out
        }
        return parse(url, json, referer, cookies, userAgent)
    }

    private fun parse(
        url: String, raw: String, referer: String?, cookies: String?, ua: String?,
    ): MediaInfo {
        val start = raw.indexOf('{'); val end = raw.lastIndexOf('}')
        require(start >= 0 && end > start) { "No video found on this page" }
        var j = JSONObject(raw.substring(start, end + 1))
        if (j.optString("_type") == "playlist") {
            j = j.optJSONArray("entries")?.optJSONObject(0) ?: j
        }

        val heightSizes = sortedMapOf<Int, Long>(compareByDescending { it })
        var bestAudio = 0L
        var hasAudioOnly = false
        val formats = j.optJSONArray("formats")
        if (formats != null) for (i in 0 until formats.length()) {
            val f = formats.optJSONObject(i) ?: continue
            val v = f.optString("vcodec", "none")
            val a = f.optString("acodec", "none")
            val h = f.optInt("height", 0)
            val size = f.optLong("filesize", 0).takeIf { it > 0 } ?: f.optLong("filesize_approx", 0)
            if (v != "none" && h >= 144) heightSizes[h] = maxOf(heightSizes[h] ?: 0L, size)
            if (v == "none" && a != "none") { hasAudioOnly = true; bestAudio = maxOf(bestAudio, size) }
        }

        val options = buildList {
            val top = heightSizes.entries.firstOrNull()
            add(QualityOption("Best", "bv*+ba/b", false, (top?.value ?: 0L) + bestAudio))
            heightSizes.forEach { (h, size) ->
                val label = when {
                    h >= 2160 -> "4K"
                    h >= 1440 -> "2K"
                    else -> "${h}p"
                }
                add(QualityOption(label, "bv*[height<=$h]+ba/b[height<=$h]/b", false,
                    if (size > 0) size + bestAudio else 0L))
            }
            if (hasAudioOnly) add(QualityOption("Audio", "ba[ext=m4a]/ba", true, bestAudio))
        }.distinctBy { it.label }

        return MediaInfo(
            url = j.optString("webpage_url").ifBlank { url },
            title = j.optString("title").ifBlank { "Untitled video" },
            thumbnail = j.optString("thumbnail").ifBlank { null },
            uploader = j.optString("uploader").ifBlank { j.optString("extractor_key").ifBlank { null } },
            durationSec = j.optDouble("duration", 0.0).toLong(),
            options = options,
            referer = referer, cookies = cookies, userAgent = ua,
            isYouTube = isYouTube(url),
        )
    }
}
