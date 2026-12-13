package com.vidgrab.app.util

import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return ""
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    return if (i <= 1) String.format(Locale.US, "%.0f %s", v, units[i])
    else String.format(Locale.US, "%.1f %s", v, units[i])
}

fun formatDuration(sec: Long): String {
    if (sec <= 0) return ""
    val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

fun formatEta(sec: Long): String = when {
    sec <= 0 -> "—"
    sec < 60 -> "${sec}s"
    sec < 3600 -> "${sec / 60}m ${sec % 60}s"
    else -> "${sec / 3600}h ${(sec % 3600) / 60}m"
}

fun extractUrl(text: String): String? =
    Regex("""https?://[^\s"'<>]+""").find(text)?.value?.trimEnd('.', ',', ')', ']')

/** yt-dlp errors are long; keep the useful "ERROR: ..." line. */
fun cleanError(msg: String?): String {
    if (msg.isNullOrBlank()) return "Something went wrong"
    val line = msg.lines().lastOrNull { it.contains("ERROR:") } ?: msg.lines().first()
    return line.substringAfter("ERROR:").trim().take(220)
}

fun isYouTube(url: String): Boolean =
    url.contains("youtube.com", true) || url.contains("youtu.be", true)
