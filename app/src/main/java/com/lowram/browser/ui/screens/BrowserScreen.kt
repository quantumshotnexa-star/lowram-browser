package com.lowram.browser.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lowram.browser.viewmodel.BrowserViewModel
import com.lowram.browser.data.model.Tab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(viewModel: BrowserViewModel = viewModel()) {
    val context = LocalContext.current
    val tabs by viewModel.tabs.collectAsState()
    val currentTabId by viewModel.currentTabId.collectAsState()
    val url by viewModel.url.collectAsState()
    val progress by viewModel.progress.collectAsState()
    val title by viewModel.title.collectAsState()
    val canGoBack by viewModel.canGoBack.collectAsState()
    val canGoForward by viewModel.canGoForward.collectAsState()
    val isBookmarked by viewModel.isBookmarked.collectAsState()
    val desktopSite by viewModel.desktopSite.collectAsState()
    val showTabSwitcher by viewModel.showTabSwitcher.collectAsState()
    val showFindInPage by viewModel.showFindInPage.collectAsState()
    val findQuery by viewModel.findQuery.collectAsState()
    val suggestions by viewModel.suggestions.collectAsState()
    val incognitoFilter by viewModel.incognitoFilter.collectAsState()
    val fullScreen by viewModel.fullScreen.collectAsState()
    val customView by viewModel.customView.collectAsState()

    var omniboxExpanded by remember { mutableStateOf(false) }
    var omniboxText by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showFindField by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf("browser") }

    val currentTab = tabs.firstOrNull { it.id == currentTabId }

    BackHandler(enabled = canGoBack) {
        viewModel.goBack()
    }
    BackHandler(enabled = !canGoBack && omniboxExpanded) {
        omniboxExpanded = false
    }
    BackHandler(enabled = fullScreen) {
        viewModel.exitFullScreen()
    }

    val view = LocalView.current
    LaunchedEffect(fullScreen) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (fullScreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        view.requestApplyInsets()
    }

    if (showTabSwitcher) {
        TabSwitcherScreen(
            tabs = tabs,
            incognitoFilter = incognitoFilter,
            onFilterChange = { viewModel.setIncognitoFilter(it) },
            onTabClick = { viewModel.switchTab(it); viewModel.setShowTabSwitcher(false) },
            onCloseTab = { viewModel.closeTab(it) },
            onNewTab = { viewModel.newTab(incognito = incognitoFilter); viewModel.setShowTabSwitcher(false) },
            onClose = { viewModel.setShowTabSwitcher(false) }
        )
        return
    }

    when (screen) {
        "bookmarks" -> {
            BookmarksScreen(viewModel, onBack = { screen = "browser" }, onOpenUrl = { u -> viewModel.loadUrl(u); screen = "browser" })
            return
        }
        "history" -> {
            HistoryScreen(viewModel, onBack = { screen = "browser" }, onOpenUrl = { u -> viewModel.loadUrl(u); screen = "browser" }, onClear = { viewModel.clearBrowsingData() })
            return
        }
        "settings" -> {
            SettingsScreen(viewModel, onBack = { screen = "browser" })
            return
        }
    }

    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(if (fullScreen) PaddingValues(0.dp) else padding)) {
            // Omnibox
            if (!fullScreen) {
            OmniboxBar(
                url = url,
                title = title,
                progress = progress,
                tabCount = tabs.size,
                expanded = omniboxExpanded,
                text = omniboxText,
                suggestions = suggestions,
                onTextChange = { omniboxText = it; viewModel.fetchSuggestions(it) },
                onExpand = { omniboxExpanded = true; omniboxText = url },
                onCollapse = { omniboxExpanded = false },
                onSubmit = { viewModel.loadUrl(omniboxText); omniboxExpanded = false },
                onClear = { omniboxText = "" ; viewModel.fetchSuggestions("") },
                onTabSwitcher = { viewModel.setShowTabSwitcher(true) },
                onRefreshStop = { if (progress < 1f && progress > 0f) viewModel.stopLoading() else viewModel.reload() },
                showMenu = showMenu,
                onShowMenu = { showMenu = true },
                onDismissMenu = { showMenu = false },
                isBookmarked = isBookmarked,
                onBookmark = { viewModel.toggleBookmark() },
                onForward = { viewModel.goForward() },
                canGoForward = canGoForward,
                onFindInPage = { viewModel.setShowFindInPage(true); showFindField = true },
                onDesktopSite = { viewModel.setDesktopSite(!desktopSite) },
                desktopSite = desktopSite,
                onShare = {
                    val i = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, url)
                    }
                    context.startActivity(Intent.createChooser(i, "Share"))
                },
                onHistory = { screen = "history" },
                onBookmarks = { screen = "bookmarks" },
                onDownloads = { /* navigate */ },
                onSettings = { screen = "settings" },
                onClearData = { viewModel.clearBrowsingData() },
                fullScreen = fullScreen,
                onFullScreen = { viewModel.setFullScreen(!fullScreen) }
            )
            }

            if (showFindInPage && !fullScreen) {
                FindInPageBar(
                    query = findQuery,
                    onQueryChange = { viewModel.findInPage(it) },
                    onClose = { viewModel.clearFind(); showFindField = false }
                )
            }

            // WebView
            val tab = currentTab
            if (tab != null) {
                key(currentTabId) {
                    AndroidView(
                        factory = { ctx -> viewModel.createWebView(ctx, tab) },
                        onRelease = { v -> viewModel.onWebViewReleased(tab.id, v) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Full-screen video / element (HTML fullscreen API)
            val cv = customView
            if (cv != null) {
                key(cv) {
                    AndroidView(
                        factory = { ctx ->
                            (cv.parent as? ViewGroup)?.removeView(cv)
                            FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                addView(cv, ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                ))
                            }
                        },
                        onRelease = { container -> container.removeAllViews() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OmniboxBar(
    url: String, title: String, progress: Float, tabCount: Int,
    expanded: Boolean, text: String, suggestions: List<String>,
    onTextChange: (String) -> Unit, onExpand: () -> Unit, onCollapse: () -> Unit,
    onSubmit: () -> Unit, onClear: () -> Unit,
    onTabSwitcher: () -> Unit, onRefreshStop: () -> Unit,
    showMenu: Boolean, onShowMenu: () -> Unit, onDismissMenu: () -> Unit,
    isBookmarked: Boolean, onBookmark: () -> Unit,
    onForward: () -> Unit, canGoForward: Boolean,
    onFindInPage: () -> Unit, onDesktopSite: () -> Unit, desktopSite: Boolean,
    onShare: () -> Unit, onHistory: () -> Unit, onBookmarks: () -> Unit,
    onDownloads: () -> Unit, onSettings: () -> Unit, onClearData: () -> Unit,
    fullScreen: Boolean = false, onFullScreen: () -> Unit = {}
) {
    Column {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 2.dp,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            if (expanded) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        IconButton(onClick = onCollapse) { Icon(Icons.Default.ArrowBack, contentDescription = null) }
                        OutlinedTextField(
                            value = text,
                            onValueChange = onTextChange,
                            placeholder = { Text("Search or type URL") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                                unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent
                            )
                        )
                        if (text.isNotEmpty()) {
                            IconButton(onClick = onClear) { Icon(Icons.Default.Clear, contentDescription = "Clear") }
                        }
                    }
                    suggestions.forEach { s ->
                        ListItem(
                            headlineContent = { Text(s) },
                            modifier = Modifier.clickable { onTextChange(s); onSubmit() }
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onExpand() }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = "Secure", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = url.ifBlank { title },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onRefreshStop) {
                        if (progress in 0.01f..0.99f) Icon(Icons.Default.Close, contentDescription = "Stop")
                        else Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                    // tab counter badge
                    BadgedBox(badge = {
                        Badge { Text(tabCount.toString()) }
                    }) {
                        IconButton(onClick = onTabSwitcher) { Icon(Icons.Default.CropSquare, contentDescription = "Tabs") }
                    }
                    Box {
                        IconButton(onClick = onShowMenu) { Icon(Icons.Default.MoreVert, contentDescription = "Menu") }
                        DropdownMenu(expanded = showMenu, onDismissRequest = onDismissMenu) {
                            DropdownMenuItem(text = { Text("Forward") }, onClick = { onForward(); onDismissMenu() }, enabled = canGoForward, leadingIcon = { Icon(Icons.Default.ArrowForward, null) })
                            DropdownMenuItem(text = { Text(if (isBookmarked) "Remove bookmark" else "Bookmark") }, onClick = { onBookmark(); onDismissMenu() }, leadingIcon = { Icon(if (isBookmarked) Icons.Default.Star else Icons.Default.StarBorder, null) })
                            DropdownMenuItem(text = { Text("Find in page") }, onClick = { onFindInPage(); onDismissMenu() }, leadingIcon = { Icon(Icons.Default.Search, null) })
                            DropdownMenuItem(text = { Text(if (desktopSite) "Mobile site" else "Desktop site") }, onClick = { onDesktopSite(); onDismissMenu() }, leadingIcon = { Icon(Icons.Default.DesktopWindows, null) })
                            DropdownMenuItem(text = { Text(if (fullScreen) "Exit full screen" else "Full screen") }, onClick = { onFullScreen(); onDismissMenu() }, leadingIcon = { Icon(Icons.Default.Fullscreen, null) })
                            DropdownMenuItem(text = { Text("Share") }, onClick = { onShare(); onDismissMenu() }, leadingIcon = { Icon(Icons.Default.Share, null) })
                            DropdownMenuItem(text = { Text("History") }, onClick = { onHistory(); onDismissMenu() }, leadingIcon = { Icon(Icons.Default.History, null) })
                            DropdownMenuItem(text = { Text("Bookmarks") }, onClick = { onBookmarks(); onDismissMenu() }, leadingIcon = { Icon(Icons.Default.Bookmarks, null) })
                            DropdownMenuItem(text = { Text("Downloads") }, onClick = { onDownloads(); onDismissMenu() }, leadingIcon = { Icon(Icons.Default.Download, null) })
                            DropdownMenuItem(text = { Text("Clear cache & data") }, onClick = { onClearData(); onDismissMenu() }, leadingIcon = { Icon(Icons.Default.Delete, null) })
                            DropdownMenuItem(text = { Text("Settings") }, onClick = { onSettings(); onDismissMenu() }, leadingIcon = { Icon(Icons.Default.Settings, null) })
                        }
                    }
                }
                if (progress in 0.01f..0.99f) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindInPageBar(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(value = query, onValueChange = onQueryChange, placeholder = { Text("Find in page") }, singleLine = true, modifier = Modifier.weight(1f))
        IconButton(onClick = onClose) { Icon(Icons.Default.Close, null) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabSwitcherScreen(
    tabs: List<Tab>, incognitoFilter: Boolean,
    onFilterChange: (Boolean) -> Unit,
    onTabClick: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onClose: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Tabs") }, navigationIcon = {
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, null) }
            })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNewTab) { Icon(Icons.Default.Add, "New tab") }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            Row(Modifier.fillMaxWidth().padding(8.dp)) {
                FilterChip(selected = !incognitoFilter, onClick = { onFilterChange(false) }, label = { Text("Standard") })
                Spacer(Modifier.width(8.dp))
                FilterChip(selected = incognitoFilter, onClick = { onFilterChange(true) }, label = { Text("Incognito") })
            }
            val filtered = tabs.filter { it.isIncognito == incognitoFilter }
            LazyColumn(contentPadding = PaddingValues(8.dp)) {
                items(filtered, key = { it.id }) { tab ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(4.dp).clickable { onTabClick(tab.id) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Public, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tab.title.ifBlank { tab.url }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tab.url, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onCloseTab(tab.id) }) { Icon(Icons.Default.Close, null) }
                        }
                    }
                }
            }
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No tabs open") }
            }
        }
    }
}
