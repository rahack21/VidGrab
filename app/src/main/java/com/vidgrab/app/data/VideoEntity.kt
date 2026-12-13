package com.vidgrab.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.File

object Status {
    const val QUEUED = "QUEUED"
    const val DOWNLOADING = "DOWNLOADING"
    const val PAUSED = "PAUSED"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
    const val CANCELLED = "CANCELLED"
}

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val thumbnailUrl: String?,
    val uploader: String?,
    val durationSec: Long,
    val formatLabel: String,
    val formatSelector: String,
    val audioOnly: Boolean,
    val referer: String?,
    val cookies: String?,
    val userAgent: String?,
    val status: String = Status.QUEUED,
    val progress: Float = 0f,
    val etaSec: Long = 0,
    val filePath: String? = null,
    val thumbPath: String? = null,
    val sizeBytes: Long = 0,
    val lastPositionMs: Long = 0,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    /** Best thumbnail source: local jpg → frame from local video → remote URL. */
    fun thumbModel(): Any? = thumbPath?.let(::File)?.takeIf { it.exists() }
        ?: (if (status == Status.COMPLETED && !audioOnly) filePath?.let(::File) else null)
        ?: thumbnailUrl
}
