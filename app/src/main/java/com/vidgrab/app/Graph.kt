package com.vidgrab.app

import android.content.Context
import android.os.Environment
import androidx.room.Room
import com.vidgrab.app.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/** Tiny service locator – keeps the project free of a DI framework. */
object Graph {
    lateinit var db: AppDatabase
        private set
    lateinit var prefs: Prefs
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun init(context: Context) {
        db = Room.databaseBuilder(context, AppDatabase::class.java, "vidgrab.db")
            .fallbackToDestructiveMigration()
            .build()
        prefs = Prefs(context)
    }

    /** App-private folder: no storage permission needed, files are available offline. */
    fun downloadDir(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        return File(base, "VidGrab").apply { mkdirs() }
    }
}

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("vidgrab_prefs", Context.MODE_PRIVATE)

    var wifiOnly: Boolean
        get() = sp.getBoolean("wifi_only", false)
        set(v) = sp.edit().putBoolean("wifi_only", v).apply()

    var backgroundPlay: Boolean
        get() = sp.getBoolean("background_play", true)
        set(v) = sp.edit().putBoolean("background_play", v).apply()
}
