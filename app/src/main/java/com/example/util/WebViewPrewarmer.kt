package com.example.util

import android.content.Context
import android.os.Build
import android.os.Looper
import android.webkit.WebSettings
import android.webkit.WebViewDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.Request

object WebViewPrewarmer {

    @Volatile
    private var prewarmed = false

    fun prewarmAsync(context: Context, url: String, scope: CoroutineScope) {
        if (prewarmed) return
        prewarmed = true

        // 1. Warm DNS, TCP, and TLS connection pool in background I/O thread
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

        // 2. Warm WebView Chromium factory cleanly on main idle queue (zero lingering WebView instance)
        val appContext = context.applicationContext
        Looper.myQueue().addIdleHandler {
            runCatching {
                WebSettings.getDefaultUserAgent(appContext)
                WebViewDatabase.getInstance(appContext)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    android.webkit.WebView.getCurrentWebViewPackage()
                }
            }
            false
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
