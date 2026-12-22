package com.lowram.browser.webview

import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.util.zip.GZIPInputStream

class AdBlocker(private val context: Context) {
    private val blocked = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    @Volatile private var loaded = false

    suspend fun load() = withContext(Dispatchers.IO) {
        if (loaded) return@withContext
        try {
            context.assets.open("ad_domains.txt.gz").use { input ->
                GZIPInputStream(input).bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        val d = line.trim().lowercase()
                        if (d.isNotEmpty()) blocked.add(d)
                    }
                }
            }
        } catch (_: Exception) { }
        loaded = true
    }

    fun isBlocked(request: WebResourceRequest): Boolean {
        if (!loaded) return false
        val host = request.url.host?.lowercase() ?: return false
        return blocked.any { domain -> host == domain || host.endsWith(".$domain") }
    }

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    companion object {
        const val BLOCKED_COUNT_DEFAULT = 0
    }
}
