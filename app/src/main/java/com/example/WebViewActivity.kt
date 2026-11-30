package com.example

import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.example.data.LauncherPrefs
import java.io.ByteArrayInputStream

class WebViewActivity : AppCompatActivity() {

    private var webView: WebView? = null
    private lateinit var progressBar: ProgressBar
    private lateinit var loadingOverlay: LinearLayout
    private var overlayHidden = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_webview)

        val targetUrl = intent.getStringExtra(EXTRA_URL) ?: LauncherPrefs.TGDIZIFILM_URL
        val customTitle = intent.getStringExtra(EXTRA_TITLE)
        val customLogoRes = intent.getIntExtra(EXTRA_LOGO_RES, 0)
            .takeIf { it != 0 } ?: com.example.data.SeriesChannelsCatalog.findLogoForUrl(targetUrl)
        progressBar = findViewById(R.id.webProgress)
        loadingOverlay = findViewById(R.id.webLoadingOverlay)

        val ivLoadingLogo = findViewById<ImageView>(R.id.ivWebLoadingLogo)
        val tvLoadingText = findViewById<TextView>(R.id.tvWebLoadingText)
        if (customLogoRes != 0) {
            ivLoadingLogo.setImageResource(customLogoRes)
        }
        if (!customTitle.isNullOrBlank()) {
            ivLoadingLogo.contentDescription = customTitle
            tvLoadingText.text = "$customTitle yükleniyor…"
        }

        val btnReload = findViewById<Button>(R.id.btnWebReload)
        val btnClose = findViewById<Button>(R.id.btnWebClose)

        btnClose.setOnClickListener { finish() }
        btnReload.setOnClickListener {
            overlayHidden = false
            loadingOverlay.alpha = 1f
            loadingOverlay.visibility = View.VISIBLE
            webView?.reload()
        }

        val wv = findViewById<WebView>(R.id.webView)
        webView = wv
        wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            loadsImagesAutomatically = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                offscreenPreRaster = true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = false
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
                if (newProgress >= 75) {
                    hideLoadingOverlay()
                }
            }
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                return false
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val host = request?.url?.host?.lowercase() ?: return null
                if (BLOCKED_TRACKER_HOSTS.any { host == it || host.endsWith(".$it") }) {
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
                return null
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                hideLoadingOverlay()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                hideLoadingOverlay()
            }
        }

        wv.loadUrl(targetUrl)
        wv.requestFocus()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val currentWv = webView
                if (currentWv != null && currentWv.canGoBack()) {
                    currentWv.goBack()
                } else {
                    finish()
                }
            }
        })
    }

    private fun hideLoadingOverlay() {
        if (overlayHidden) return
        overlayHidden = true
        loadingOverlay.animate()
            .alpha(0f)
            .setDuration(180L)
            .withEndAction { loadingOverlay.visibility = View.GONE }
            .start()
    }

    override fun onDestroy() {
        webView?.let { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.stopLoading()
            wv.clearHistory()
            wv.removeAllViews()
            wv.destroy()
        }
        webView = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URL = "extra_url"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_LOGO_RES = "extra_logo_res"

        private val BLOCKED_TRACKER_HOSTS = listOf(
            "doubleclick.net",
            "googlesyndication.com",
            "google-analytics.com",
            "googletagmanager.com",
            "adservice.google.com",
            "connect.facebook.net",
            "mc.yandex.ru"
        )
    }
}
