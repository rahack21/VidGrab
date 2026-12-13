package com.vidgrab.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE id = :id")
    suspend fun get(id: String): VideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(video: VideoEntity)

    @Query("UPDATE videos SET status = :status, error = :error WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, error: String?)

    /** Called from the yt-dlp progress callback (already on a background thread). */
    @Query("UPDATE videos SET progress = :progress, etaSec = :eta WHERE id = :id")
    fun updateProgressBlocking(id: String, progress: Float, eta: Long)

    @Query(
        "UPDATE videos SET status = 'COMPLETED', progress = 100, filePath = :path, " +
            "thumbPath = :thumb, sizeBytes = :size, error = NULL WHERE id = :id"
    )
    suspend fun markCompleted(id: String, path: String, thumb: String?, size: Long)

    @Query("UPDATE videos SET lastPositionMs = :pos WHERE id = :id")
    suspend fun updatePosition(id: String, pos: Long)

    @Query("DELETE FROM videos WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(entities = [VideoEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao
}
