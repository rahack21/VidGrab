package com.vidgrab.app.ui.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vidgrab.app.ui.theme.Violet
import com.vidgrab.app.util.isYouTube
import java.net.URLEncoder

private const val START_PAGE = "https://www.google.com"

private val QuickSites = listOf(
    "YouTube" to "https://m.youtube.com",
    "Instagram" to "https://www.instagram.com",
    "Facebook" to "https://m.facebook.com",
    "X" to "https://x.com",
    "Vimeo" to "https://vimeo.com",
    "Dailymotion" to "https://www.dailymotion.com",
    "Reddit" to "https://www.reddit.com",
)

private val MEDIA_EXT = listOf(".mp4", ".webm", ".m3u8", ".mkv", ".mov", ".m4v", ".mpd", ".3gp")

/** Holds the WebView across tab switches so the page isn't reloaded. */
class BrowserState(val webView: WebView) {
    var url by mutableStateOf("")
    var progress by mutableIntStateOf(0)
    var canGoBack by mutableStateOf(false)
    val detected = mutableStateListOf<String>()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun rememberBrowserState(): BrowserState {
    val context = LocalContext.current
    val state = remember {
        val wv = WebView(context)
        val st = BrowserState(wv)
        val main = Handler(Looper.getMainLooper())
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) { st.progress = newProgress }
        }
        wv.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                st.url = url.orEmpty()
                st.detected.clear()
            }
            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                if (url != null) st.url = url
                st.canGoBack = view?.canGoBack() == true
            }
            // Sniff network requests for direct media streams (mp4 / HLS / DASH)
            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val u = request?.url ?: return null
                val path = u.path?.lowercase().orEmpty()
                val s = u.toString()
                if (MEDIA_EXT.any { path.endsWith(it) } && !isYouTube(s) && !s.contains("googlevideo.com")) {
                    main.post { if (s !in st.detected) { st.detected.add(0, s); if (st.detected.size > 30) st.detected.removeAt(st.detected.lastIndex) } }
                }
                return null
            }
        }
        wv.loadUrl(START_PAGE)
        st
    }
    DisposableEffect(Unit) { onDispose { state.webView.destroy() } }
    return state
}

private fun toUrl(input: String): String {
    val t = input.trim()
    return when {
        t.startsWith("http://") || t.startsWith("https://") -> t
        t.contains(' ') || !t.contains('.') -> "https://www.google.com/search?q=" + URLEncoder.encode(t, "UTF-8")
        else -> "https://$t"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    state: BrowserState,
    onGrab: (url: String, referer: String?, cookies: String?, userAgent: String?) -> Unit,
) {
    var address by remember { mutableStateOf(state.url) }
    var editing by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    LaunchedEffect(state.url, editing) { if (!editing) address = state.url }

    BackHandler(enabled = state.canGoBack) { state.webView.goBack() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.statusBarsPadding().padding(start = 4.dp, end = 4.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { state.webView.goBack() }, enabled = state.canGoBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                }
                TextField(
                    value = address,
                    onValueChange = { address = it },
                    modifier = Modifier.weight(1f).onFocusChanged { editing = it.isFocused },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    placeholder = { Text("Search or type a URL") },
                    leadingIcon = { Icon(Icons.Rounded.Public, null, Modifier.size(20.dp)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        state.webView.loadUrl(toUrl(address)); focus.clearFocus()
                    }),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                )
                IconButton(onClick = { state.webView.reload() }) { Icon(Icons.Rounded.Refresh, "Reload") }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(QuickSites) { (name, link) ->
                    AssistChip(onClick = { state.webView.loadUrl(link) }, label = { Text(name) }, shape = RoundedCornerShape(12.dp))
                }
            }
            if (state.progress in 1..99) {
                LinearProgressIndicator(progress = { state.progress / 100f }, modifier = Modifier.fillMaxWidth().height(2.dp))
            } else Spacer(Modifier.height(2.dp))
            AndroidView(
                factory = {
                    (state.webView.parent as? ViewGroup)?.removeView(state.webView)
                    state.webView
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }

        ExtendedFloatingActionButton(
            onClick = { showSheet = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = Violet,
            contentColor = Color.White,
            icon = {
                BadgedBox(badge = {
                    if (state.detected.isNotEmpty()) Badge { Text("${state.detected.size}") }
                }) { Icon(Icons.Rounded.Download, null) }
            },
            text = { Text("Download") },
        )
    }

    if (showSheet) {
        val ua = state.webView.settings.userAgentString
        ModalBottomSheet(onDismissRequest = { showSheet = false }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)
                    .navigationBarsPadding().padding(bottom = 16.dp)
            ) {
                Text("Download from this page", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(12.dp))
                ListItem(
                    headlineContent = { Text("Smart detect (recommended)") },
                    supportingContent = { Text(state.url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = { Icon(Icons.Rounded.AutoAwesome, null, tint = Violet) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickableItem {
                        showSheet = false
                        val cookies = if (isYouTube(state.url)) null else CookieManager.getInstance().getCookie(state.url)
                        onGrab(state.url, null, cookies, null)
                    },
                )
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text(
                    if (state.detected.isEmpty()) "No direct streams yet — play the video on the page and they'll appear here."
                    else "Detected media streams",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
                state.detected.forEach { media ->
                    val uri = Uri.parse(media)
                    ListItem(
                        headlineContent = { Text(uri.lastPathSegment ?: media, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(uri.host.orEmpty()) },
                        leadingContent = { Icon(Icons.Rounded.Movie, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickableItem {
                            showSheet = false
                            onGrab(media, state.url, CookieManager.getInstance().getCookie(media), ua)
                        },
                    )
                }
            }
        }
    }
}

private fun Modifier.clickableItem(onClick: () -> Unit): Modifier =
    this.then(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick))
