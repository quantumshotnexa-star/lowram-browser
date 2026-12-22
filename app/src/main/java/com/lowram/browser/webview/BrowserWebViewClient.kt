package com.lowram.browser.webview

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.lowram.browser.data.repository.HistoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class BrowserWebViewClient(
    private val adBlocker: AdBlocker,
    private val historyRepository: HistoryRepository,
    private val scope: CoroutineScope,
    private val onPageStarted: (String) -> Unit,
    private val onPageFinished: (String, String) -> Unit
) : WebViewClient() {

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        if (adBlocker.isBlocked(request)) return adBlocker.emptyResponse()
        return super.shouldInterceptRequest(view, request)
    }

    override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
        super.onPageStarted(view, url, favicon)
        onPageStarted(url)
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        val title = view.title ?: url
        onPageFinished(url, title)
        scope.launch { historyRepository.add(url, title) }
    }
}
