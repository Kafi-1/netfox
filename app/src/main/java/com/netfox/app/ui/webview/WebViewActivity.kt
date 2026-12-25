package com.netfox.app.ui.webview

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.URLUtil
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.netfox.app.R
import com.netfox.app.data.model.StreamingProvider
import com.netfox.app.ui.downloads.DownloadService
import com.netfox.app.util.UrlGuard
import org.json.JSONObject

/**
 * In-app browser used by the Streaming Hub (playback mode WEBVIEW).
 *
 * Security posture:
 *  - loads only http(s) URLs whose host is on the provider allowlist;
 *    everything else is handed to the device browser,
 *  - no JavaScript bridge is ever added, so no native object is exposed to
 *    untrusted pages,
 *  - non-web schemes (intent://, file://, content://, javascript: ...) are
 *    blocked, and only http/https/mailto/tel may be launched externally,
 *  - mixed content is disallowed; no network-security protections are relaxed.
 */
class WebViewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PROVIDER = "provider"
        private const val WEBVIEW_STATE = "webview_state"

        fun start(context: Context, provider: StreamingProvider) {
            context.startActivity(
                Intent(context, WebViewActivity::class.java).putExtra(EXTRA_PROVIDER, provider)
            )
        }
    }

    private lateinit var provider: StreamingProvider
    private lateinit var allowedDomains: List<String>

    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar
    private lateinit var tvTitle: TextView
    private lateinit var loadingLayout: LinearLayout
    private lateinit var errorLayout: LinearLayout
    private lateinit var tvError: TextView
    private lateinit var fullscreenContainer: FrameLayout

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var firstLoad = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val p = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_PROVIDER, StreamingProvider::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_PROVIDER)
        }
        if (p == null) {
            finish()
            return
        }
        provider = p
        allowedDomains = p.allowedDomains.ifEmpty { UrlGuard.defaultAllowedDomains(p.websiteUrl) }

        setContentView(R.layout.activity_webview)

        webView = findViewById(R.id.webView)
        progress = findViewById(R.id.progress)
        tvTitle = findViewById(R.id.tvTitle)
        loadingLayout = findViewById(R.id.loadingLayout)
        errorLayout = findViewById(R.id.errorLayout)
        tvError = findViewById(R.id.tvError)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)

        tvTitle.text = provider.providerName

        setupWebView()
        setupToolbar()

        val restored = savedInstanceState?.getBundle(WEBVIEW_STATE)
        if (restored != null) {
            firstLoad = false
            loadingLayout.visibility = View.GONE
            webView.restoreState(restored)
        } else {
            webView.loadUrl(provider.websiteUrl)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    customView != null -> hideFullscreen()
                    webView.canGoBack() -> webView.goBack()
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.setBackgroundColor(getColor(R.color.netflix_black))

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.loadsImagesAutomatically = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.mediaPlaybackRequiresUserGesture = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        if (provider.userAgent.isNotBlank()) {
            settings.userAgentString = provider.userAgent
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.webViewClient = AppWebViewClient()
        webView.webChromeClient = AppChromeClient()
        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            if (UrlGuard.isHttpUrl(url)) {
                val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                val pageUrl = webView.url ?: provider.websiteUrl
                val headers = JSONObject().apply {
                    put("User-Agent", userAgent)
                    put("Referer", pageUrl)
                    CookieManager.getInstance().getCookie(url)?.let { put("Cookie", it) }
                }.toString()
                DownloadService.start(
                    context = this,
                    id = url.hashCode().toString(),
                    title = fileName,
                    url = url,
                    posterUrl = "",
                    referer = pageUrl,
                    headersJson = headers
                )
                Toast.makeText(this, "Download started: $fileName", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupToolbar() {
        findViewById<TextView>(R.id.btnBack).setOnClickListener {
            if (customView != null) hideFullscreen()
            else if (webView.canGoBack()) webView.goBack()
            else finish()
        }
        findViewById<TextView>(R.id.btnReload).setOnClickListener {
            errorLayout.visibility = View.GONE
            webView.reload()
        }
        findViewById<TextView>(R.id.btnOpen).setOnClickListener {
            openExternal(webView.url ?: provider.websiteUrl)
        }
        findViewById<Button>(R.id.btnRetry).setOnClickListener {
            errorLayout.visibility = View.GONE
            val current = webView.url
            if (current != null) webView.reload() else webView.loadUrl(provider.websiteUrl)
        }
        findViewById<Button>(R.id.btnErrorExternal).setOnClickListener {
            openExternal(webView.url ?: provider.websiteUrl)
        }
    }

    /** Returns true when the URL was handled (blocked in-app) and must not load. */
    private fun handleUrl(url: String): Boolean {
        if (UrlGuard.isHttpUrl(url)) {
            return if (UrlGuard.isAllowed(url, allowedDomains)) {
                false // keep inside the approved domain allowlist
            } else {
                openExternal(url)
                true
            }
        }
        // Non-web schemes: allow only safe ones externally, block the rest.
        if (UrlGuard.isExternallyLaunchableScheme(url)) {
            openExternal(url)
        }
        return true
    }

    private fun openExternal(url: String) {
        if (!UrlGuard.isExternallyLaunchableScheme(url)) return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "No app available to open this link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showError(message: String) {
        loadingLayout.visibility = View.GONE
        progress.visibility = View.GONE
        errorLayout.visibility = View.VISIBLE
        tvError.text = message
    }

    private fun showFullscreen(view: View?, callback: WebChromeClient.CustomViewCallback?) {
        if (customView != null) {
            callback?.onCustomViewHidden()
            return
        }
        customView = view
        customViewCallback = callback
        if (view != null) {
            fullscreenContainer.addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        fullscreenContainer.visibility = View.VISIBLE
    }

    private fun hideFullscreen() {
        fullscreenContainer.removeAllViews()
        fullscreenContainer.visibility = View.GONE
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::webView.isInitialized) {
            val state = Bundle()
            webView.saveState(state)
            outState.putBundle(WEBVIEW_STATE, state)
        }
    }

    override fun onResume() {
        super.onResume()
        if (::webView.isInitialized) webView.onResume()
    }

    override fun onPause() {
        if (::webView.isInitialized) webView.onPause()
        CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onDestroy() {
        if (fullscreenContainer.visibility == View.VISIBLE) hideFullscreen()
        if (::webView.isInitialized) {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }

    // ------------------------------------------------------------------ clients

    private inner class AppWebViewClient : WebViewClient() {

        override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?
        ): Boolean {
            val url = request?.url?.toString() ?: return false
            return handleUrl(url)
        }

        @Deprecated("Deprecated in Java")
        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
            return url != null && handleUrl(url)
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
            if (firstLoad) loadingLayout.visibility = View.VISIBLE
            progress.visibility = View.VISIBLE
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            firstLoad = false
            loadingLayout.visibility = View.GONE
            progress.visibility = View.GONE
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?
        ) {
            if (request?.isForMainFrame == true) {
                showError("Could not load the page.\n${error?.description ?: "Network error."}")
            }
        }
    }

    private inner class AppChromeClient : WebChromeClient() {

        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            progress.progress = newProgress
            progress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            if (!title.isNullOrBlank()) tvTitle.text = title
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            showFullscreen(view, callback)
        }

        override fun onHideCustomView() {
            hideFullscreen()
        }
    }
}