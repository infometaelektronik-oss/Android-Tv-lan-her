package com.example.util

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.Request

object WebViewPrewarmer {

    @Volatile
    private var prewarmed = false

    fun prewarmAsync(@Suppress("UNUSED_PARAMETER") context: Context, url: String, scope: CoroutineScope) {
        if (prewarmed) return
        prewarmed = true

        // Warm DNS, TCP, and TLS connection pool only (zero Chromium RAM in launcher process)
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .head()
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android TV) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36")
                    .build()
                TvImageLoader.httpClient.newCall(req).execute().close()
            }
        }
    }

    fun prewarmHosts(urls: List<String>, scope: CoroutineScope) {
        urls.forEach { url ->
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .head()
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android TV) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36")
                        .build()
                    TvImageLoader.httpClient.newCall(req).execute().close()
                }
            }
        }
    }
}
