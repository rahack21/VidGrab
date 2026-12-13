package com.vidgrab.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vidgrab.app.data.Status
import com.vidgrab.app.ui.browser.BrowserScreen
import com.vidgrab.app.ui.browser.rememberBrowserState
import com.vidgrab.app.ui.downloads.DownloadsScreen
import com.vidgrab.app.ui.home.HomeScreen
import com.vidgrab.app.ui.home.HomeViewModel
import com.vidgrab.app.ui.library.LibraryScreen
import com.vidgrab.app.ui.library.LibraryViewModel
import com.vidgrab.app.ui.settings.SettingsScreen

private data class Tab(val label: String, val icon: ImageVector)

private val Tabs = listOf(
    Tab("Home", Icons.Rounded.Home),
    Tab("Browser", Icons.Rounded.Explore),
    Tab("Downloads", Icons.Rounded.Downloading),
    Tab("Library", Icons.Rounded.VideoLibrary),
)

@Composable
fun MainScreen(
    sharedUrl: String?,
    onSharedConsumed: () -> Unit,
    requestedTab: Int?,
    onTabConsumed: () -> Unit,
) {
    val home: HomeViewModel = viewModel()
    val library: LibraryViewModel = viewModel()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val browser = rememberBrowserState()
    val active by library.active.collectAsStateWithLifecycle()
    val runningCount = active.count { it.status == Status.DOWNLOADING || it.status == Status.QUEUED }

    LaunchedEffect(sharedUrl) {
        sharedUrl?.let { home.load(it); tab = 0; showSettings = false; onSharedConsumed() }
    }
    LaunchedEffect(requestedTab) {
        requestedTab?.let { tab = it; showSettings = false; onTabConsumed() }
    }

    if (showSettings) {
        BackHandler { showSettings = false }
        SettingsScreen(onBack = { showSettings = false })
        return
    }

    BackHandler(enabled = tab != 0 && !(tab == 1 && browser.canGoBack)) { tab = 0 }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
                Tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = {
                            BadgedBox(badge = {
                                if (i == 2 && runningCount > 0) Badge { Text("$runningCount") }
                            }) { Icon(t.icon, contentDescription = t.label) }
                        },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                0 -> HomeScreen(home, onOpenSettings = { showSettings = true }, onQueued = { tab = 2 })
                1 -> BrowserScreen(browser) { url, referer, cookies, ua ->
                    home.load(url, referer, cookies, ua)
                    tab = 0
                }
                2 -> DownloadsScreen(library)
                3 -> LibraryScreen(library)
            }
        }
    }
}
