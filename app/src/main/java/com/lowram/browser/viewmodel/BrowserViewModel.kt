package com.lowram.browser.viewmodel

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lowram.browser.data.db.AppDatabase
import com.lowram.browser.data.model.Tab
import com.lowram.browser.data.repository.BookmarkRepository
import com.lowram.browser.data.repository.HistoryRepository
import com.lowram.browser.webview.AdBlocker
import com.lowram.browser.webview.BrowserWebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class BrowserViewModel(app: Application) : AndroidViewModel(app) {
    val adBlocker = AdBlocker(app)
    private val db = DbHolder.get(app)
    val bookmarkRepo = BookmarkRepository(db.bookmarkDao())
    val historyRepo = HistoryRepository(db.historyDao())

    private val _tabs = MutableStateFlow<List<Tab>>(emptyList())
    val tabs: StateFlow<List<Tab>> = _tabs.asStateFlow()

    private val _currentTabId = MutableStateFlow<String?>(null)
    val currentTabId: StateFlow<String?> = _currentTabId.asStateFlow()

    private val _url = MutableStateFlow("")
    val url: StateFlow<String> = _url.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private val _title = MutableStateFlow("")
    val title: StateFlow<String> = _title.asStateFlow()

    private val _canGoBack = MutableStateFlow(false)
    val canGoBack: StateFlow<Boolean> = _canGoBack.asStateFlow()

    private val _canGoForward = MutableStateFlow(false)
    val canGoForward: StateFlow<Boolean> = _canGoForward.asStateFlow()

    private val _isBookmarked = MutableStateFlow(false)
    val isBookmarked: StateFlow<Boolean> = _isBookmarked.asStateFlow()

    private val _desktopSite = MutableStateFlow(false)
    val desktopSite: StateFlow<Boolean> = _desktopSite.asStateFlow()

    private val _showTabSwitcher = MutableStateFlow(false)
    val showTabSwitcher: StateFlow<Boolean> = _showTabSwitcher.asStateFlow()

    private val _showFindInPage = MutableStateFlow(false)
    val showFindInPage: StateFlow<Boolean> = _showFindInPage.asStateFlow()

    private val _findQuery = MutableStateFlow("")
    val findQuery: StateFlow<String> = _findQuery.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _incognitoFilter = MutableStateFlow(false)
    val incognitoFilter: StateFlow<Boolean> = _incognitoFilter.asStateFlow()

    private val _fullScreen = MutableStateFlow(false)
    val fullScreen: StateFlow<Boolean> = _fullScreen.asStateFlow()

    private val _customView = MutableStateFlow<android.view.View?>(null)
    val customView: StateFlow<android.view.View?> = _customView.asStateFlow()

    private var customViewCallback: android.webkit.WebChromeClient.CustomViewCallback? = null

    private val tabStates = mutableMapOf<String, Bundle>()
    private var currentWebView: WebView? = null

    init {
        viewModelScope.launch { adBlocker.load() }
        newTab()
    }

    fun currentTab(): Tab? = _tabs.value.firstOrNull { it.id == _currentTabId.value }

    fun newTab(url: String = "https://www.google.com", incognito: Boolean = false) {
        val tab = Tab(id = UUID.randomUUID().toString(), url = url, isIncognito = incognito)
        _tabs.value = _tabs.value + tab
        switchTab(tab.id)
    }

    fun switchTab(id: String) {
        // save current webview state before switching
        currentWebView?.let { wv ->
            val cur = _currentTabId.value
            if (cur != null) {
                try {
                    val b = Bundle()
                    wv.saveState(b)
                    tabStates[cur] = b
                } catch (_: Exception) { }
            }
            wv.stopLoading()
        }
        // destroy current webview lazily: handled by Compose onRelease; but remove reference
        currentWebView = null
        _currentTabId.value = id
        val tab = _tabs.value.firstOrNull { it.id == id }
        _url.value = tab?.url ?: ""
        _title.value = tab?.title ?: ""
        _progress.value = 0f
        checkIncognitoCleanup()
    }

    fun onWebViewCreated(wv: WebView, tab: Tab) {
        currentWebView = wv
    }

    fun onWebViewReleased(tabId: String, wv: WebView) {
        try {
            val b = Bundle()
            wv.saveState(b)
            tabStates[tabId] = b
        } catch (_: Exception) { }
        wv.stopLoading()
        wv.removeAllViews()
        wv.destroy()
        if (currentWebView == wv) currentWebView = null
        // capture title/url into tab list
        // (best effort; title/url already updated via callbacks)
    }

    fun closeTab(id: String) {
        val tab = _tabs.value.firstOrNull { it.id == id } ?: return
        val wasIncognito = tab.isIncognito
        // remove state
        tabStates.remove(id)
        val remaining = _tabs.value.filter { it.id != id }
        _tabs.value = remaining
        if (_currentTabId.value == id) {
            if (remaining.isNotEmpty()) {
                switchTab(remaining.last().id)
            } else {
                newTab(incognito = false)
            }
        }
        if (wasIncognito) {
            val anyIncognito = remaining.any { it.isIncognito }
            if (!anyIncognito) wipeIncognitoData()
        }
        // destroy webview if current
        // Compose onRelease handles view destruction on recomposition
    }

    private fun wipeIncognitoData() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
                (getApplication() as? android.app.Application)?.cacheDir?.deleteRecursively()
            } catch (_: Exception) { }
        }
    }

    private fun checkIncognitoCleanup() { /* no-op: handled on close */ }

    fun createWebView(context: Context, tab: Tab): WebView {
        val wv = WebView(context)
        val s = wv.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.loadWithOverviewMode = true
        s.useWideViewPort = true
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.cacheMode = WebSettings.LOAD_DEFAULT
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        if (_desktopSite.value) {
            s.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        }
        // geolocation disabled by default
        s.setGeolocationEnabled(false)

        val client = BrowserWebViewClient(
            adBlocker = adBlocker,
            historyRepository = historyRepo,
            scope = viewModelScope,
            onPageStarted = { u ->
                _url.value = u
                _progress.value = 0.1f
                updateTab(tab.id, url = u)
            },
            onPageFinished = { u, t ->
                _url.value = u
                _title.value = t
                _progress.value = 1f
                updateTab(tab.id, url = u, title = t)
                viewModelScope.launch { checkBookmark(u) }
            }
        )
        wv.webViewClient = client
        wv.webChromeClient = object : android.webkit.WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                _progress.value = newProgress / 100f
                _canGoBack.value = view.canGoBack()
                _canGoForward.value = view.canGoForward()
            }
            override fun onReceivedTitle(view: WebView, title: String?) {
                if (!title.isNullOrBlank()) {
                    _title.value = title
                    updateTab(tab.id, title = title)
                }
            }
            override fun onShowCustomView(view: android.view.View?, callback: CustomViewCallback?) {
                customViewCallback = callback
                _customView.value = view
                _fullScreen.value = true
            }
            override fun onHideCustomView() {
                try { customViewCallback?.onCustomViewHidden() } catch (_: Exception) { }
                customViewCallback = null
                _customView.value = null
                _fullScreen.value = false
            }
        }

        val bundle = tabStates[tab.id]
        if (bundle != null) {
            wv.restoreState(bundle)
        } else {
            wv.loadUrl(tab.url.ifBlank { "https://www.google.com" })
        }
        try {
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(wv) { view, insets ->
                view.requestLayout()
                insets
            }
        } catch (_: Exception) { }
        currentWebView = wv
        onWebViewCreated(wv, tab)
        return wv
    }

    private fun updateTab(id: String, url: String? = null, title: String? = null) {
        _tabs.value = _tabs.value.map { t ->
            if (t.id == id) t.copy(
                url = url ?: t.url,
                title = title ?: t.title
            ) else t
        }
    }

    private suspend fun checkBookmark(url: String) {
        _isBookmarked.value = bookmarkRepo.isBookmarked(url)
    }

    fun goBack() {
        currentWebView?.let { if (it.canGoBack()) it.goBack() }
    }

    fun goForward() {
        currentWebView?.let { if (it.canGoForward()) it.goForward() }
    }

    fun reload() {
        currentWebView?.reload()
    }

    fun stopLoading() {
        currentWebView?.stopLoading()
    }

    fun loadUrl(input: String) {
        val url = normalizeUrl(input)
        _url.value = url
        currentWebView?.loadUrl(url)
        updateTab(_currentTabId.value ?: return, url = url)
    }

    private fun normalizeUrl(input: String): String {
        val t = input.trim()
        if (t.isEmpty()) return "https://www.google.com"
        if (t.startsWith("http://") || t.startsWith("https://")) return t
        if (t.contains(".") && !t.contains(" ")) return "https://$t"
        return "https://www.google.com/search?q=${java.net.URLEncoder.encode(t, "UTF-8")}"
    }

    fun toggleBookmark() {
        viewModelScope.launch {
            val u = _url.value
            val t = _title.value.ifBlank { u }
            bookmarkRepo.toggle(u, t)
            _isBookmarked.value = bookmarkRepo.isBookmarked(u)
        }
    }

    fun setDesktopSite(enabled: Boolean) {
        _desktopSite.value = enabled
        // reload with new UA
        val u = _url.value
        currentWebView?.let { wv ->
            val s = wv.settings
            s.userAgentString = if (enabled)
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
            else android.webkit.WebSettings.getDefaultUserAgent(getApplication())
            wv.reload()
        }
    }

    fun findInPage(query: String) {
        _findQuery.value = query
        currentWebView?.findAllAsync(query)
    }

    fun clearFind() {
        _showFindInPage.value = false
        _findQuery.value = ""
        currentWebView?.clearMatches()
    }

    fun setShowTabSwitcher(v: Boolean) { _showTabSwitcher.value = v }
    fun setShowFindInPage(v: Boolean) { _showFindInPage.value = v }
    fun setIncognitoFilter(v: Boolean) { _incognitoFilter.value = v }

    fun setFullScreen(v: Boolean) { _fullScreen.value = v }
    fun exitFullScreen() {
        try { customViewCallback?.onCustomViewHidden() } catch (_: Exception) { }
        customViewCallback = null
        _customView.value = null
        _fullScreen.value = false
    }
    fun hideCustomView() {
        try { customViewCallback?.onCustomViewHidden() } catch (_: Exception) { }
        customViewCallback = null
        _customView.value = null
        _fullScreen.value = false
    }

    fun clearBrowsingData() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
                getApplication<android.app.Application>().cacheDir.deleteRecursively()
                getApplication<android.app.Application>().externalCacheDir?.deleteRecursively()
                historyRepo.clear()
            } catch (_: Exception) { }
        }
    }

    fun fetchSuggestions(query: String) {
        if (query.isBlank()) { _suggestions.value = emptyList(); return }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val url = "https://duckduckgo.com/ac/?q=${java.net.URLEncoder.encode(query, "UTF-8")}&type=list"
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 3000
                conn.readTimeout = 3000
                val text = conn.inputStream.bufferedReader().readText()
                val arr = JSONArray(text)
                val list = mutableListOf<String>()
                if (arr.length() > 1) {
                    val sugs = arr.getJSONArray(1)
                    for (i in 0 until sugs.length()) list.add(sugs.getString(i))
                }
                _suggestions.value = list.take(6)
            } catch (_: Exception) {
                _suggestions.value = emptyList()
            }
        }
    }

    fun getCurrentWebView(): WebView? = currentWebView

    override fun onCleared() {
        super.onCleared()
        currentWebView?.destroy()
        currentWebView = null
    }
}

object DbHolder {
    @Volatile private var instance: AppDatabase? = null
    fun get(app: Application): AppDatabase = instance ?: synchronized(this) {
        instance ?: androidx.room.Room.databaseBuilder(app, AppDatabase::class.java, "browser.db").build().also { instance = it }
    }
}