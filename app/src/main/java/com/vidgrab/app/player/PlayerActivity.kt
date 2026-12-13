package com.vidgrab.app.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import com.google.common.util.concurrent.ListenableFuture
import com.vidgrab.app.Graph
import kotlinx.coroutines.launch
import java.io.File

/**
 * Full-screen offline player. Built-in controls include seek, ±10s, playback
 * speed, audio/subtitle track selection (gear icon) and a fullscreen/rotate toggle.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_ID = "video_id"
        fun intent(ctx: Context, id: String): Intent =
            Intent(ctx, PlayerActivity::class.java).putExtra(EXTRA_ID, id)
    }

    private lateinit var playerView: PlayerView
    private var videoId: String? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        videoId = intent.getStringExtra(EXTRA_ID)
        if (videoId == null) { finish(); return }

        playerView = PlayerView(this).apply {
            setBackgroundColor(Color.BLACK)
            keepScreenOn = true
            setShowNextButton(false)
            setShowPreviousButton(false)
            setShowSubtitleButton(true)
            controllerAutoShow = true
            setFullscreenButtonClickListener { isFullscreen ->
                requestedOrientation = if (isFullscreen) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        setContentView(playerView)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.getOrNull()?.let(::onControllerReady)
        }, ContextCompat.getMainExecutor(this))
    }

    private fun onControllerReady(c: MediaController) {
        controller = c
        playerView.player = c
        val id = videoId ?: return
        lifecycleScope.launch {
            val v = Graph.db.videoDao().get(id)
            val path = v?.filePath
            if (v == null || path == null || !File(path).exists()) {
                Toast.makeText(this@PlayerActivity, "File not found", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            if (c.currentMediaItem?.mediaId != v.id) {
                val meta = MediaMetadata.Builder()
                    .setTitle(v.title)
                    .setArtist(v.uploader)
                    .apply { v.thumbPath?.let { setArtworkUri(Uri.fromFile(File(it))) } }
                    .build()
                val item = MediaItem.Builder()
                    .setMediaId(v.id)
                    .setUri(Uri.fromFile(File(path)))
                    .setMediaMetadata(meta)
                    .build()
                // Resume where the user left off (unless they were at the very end)
                val resume = v.lastPositionMs.takeIf {
                    it > 0 && (v.durationSec == 0L || it < v.durationSec * 1000 - 5_000)
                } ?: 0L
                c.setMediaItem(item, resume)
                c.prepare()
            }
            c.play()
        }
    }

    override fun onStop() {
        controller?.let { c ->
            val id = videoId
            val pos = if (c.playbackState == Player.STATE_ENDED) 0L else c.currentPosition
            if (id != null) Graph.appScope.launch { Graph.db.videoDao().updatePosition(id, pos) }
            if (!Graph.prefs.backgroundPlay) c.pause()
        }
        if (::playerView.isInitialized) playerView.player = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
        super.onStop()
    }
}
