package com.vidgrab.app.ui.home

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vidgrab.app.download.DownloadController
import com.vidgrab.app.engine.MediaInfo
import com.vidgrab.app.engine.QualityOption
import com.vidgrab.app.engine.VideoInfoFetcher
import com.vidgrab.app.util.cleanError
import com.vidgrab.app.util.extractUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface HomeState {
    data object Idle : HomeState
    data object Loading : HomeState
    data class Error(val message: String) : HomeState
    data class Ready(val info: MediaInfo) : HomeState
}

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    var url by mutableStateOf("")
        private set
    var state by mutableStateOf<HomeState>(HomeState.Idle)
        private set
    var selected by mutableStateOf<QualityOption?>(null)

    private var job: Job? = null
    private var lastHeaders: Triple<String?, String?, String?> = Triple(null, null, null)

    fun onUrlChange(value: String) { url = value }

    fun clear() { job?.cancel(); url = ""; state = HomeState.Idle }

    /** Called from share-intent / browser with optional headers for protected streams. */
    fun load(link: String, referer: String? = null, cookies: String? = null, ua: String? = null) {
        url = link
        fetch(referer, cookies, ua)
    }

    fun retry() = fetch(lastHeaders.first, lastHeaders.second, lastHeaders.third)

    fun fetch(referer: String? = null, cookies: String? = null, ua: String? = null) {
        val link = extractUrl(url) ?: url.trim()
        if (link.isBlank()) return
        if (!link.startsWith("http")) { state = HomeState.Error("Please paste a valid link (https://…)"); return }
        lastHeaders = Triple(referer, cookies, ua)
        job?.cancel()
        state = HomeState.Loading
        job = viewModelScope.launch {
            state = try {
                val info = VideoInfoFetcher.fetch(getApplication(), link, referer, cookies, ua)
                selected = info.options.firstOrNull()
                HomeState.Ready(info)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HomeState.Error(cleanError(e.message))
            }
        }
    }

    fun download(onQueued: () -> Unit) {
        val ready = state as? HomeState.Ready ?: return
        val option = selected ?: return
        viewModelScope.launch {
            DownloadController.start(getApplication(), ready.info, option)
            Toast.makeText(getApplication(), "Download started", Toast.LENGTH_SHORT).show()
            url = ""
            state = HomeState.Idle
            onQueued()
        }
    }
}
