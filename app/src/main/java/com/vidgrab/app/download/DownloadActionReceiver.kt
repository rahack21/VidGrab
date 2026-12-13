package com.vidgrab.app.download

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vidgrab.app.Graph
import kotlinx.coroutines.launch

/** Handles Pause / Cancel buttons on the progress notification. */
class DownloadActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_PAUSE = "com.vidgrab.app.PAUSE"
        const val ACTION_CANCEL = "com.vidgrab.app.CANCEL"
        const val EXTRA_ID = "id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val app = context.applicationContext
        val pending = goAsync()
        Graph.appScope.launch {
            try {
                when (intent.action) {
                    ACTION_PAUSE -> DownloadController.pause(app, id)
                    ACTION_CANCEL -> DownloadController.cancel(app, id)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
