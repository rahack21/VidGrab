package com.vidgrab.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.vidgrab.app.download.Notifier
import com.vidgrab.app.engine.Engine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class VidGrabApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        Notifier.createChannels(this)
        // Warm up the yt-dlp engine in the background (first launch extracts Python).
        Graph.appScope.launch(Dispatchers.IO) {
            runCatching { Engine.ensureReady(this@VidGrabApp) }
        }
    }

    // Coil loader that can also pull frames out of local video files for offline thumbnails.
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
}
