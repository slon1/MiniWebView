package com.defaultcompany.miniwebview

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import java.net.URISyntaxException
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import org.json.JSONException
import org.json.JSONObject
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Полноэкранный WebView без адресной строки и кнопок.
 * Навигация внутри сайта; переходы на чужие домены блокируются/уходят во внешний браузер.
 */
class WebActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var webView: WebView? = null
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private val allowedHosts = mutableSetOf<String>()
    private val allowedExternalSchemes = EXTERNAL_SCHEMES.toMutableSet()
    private var extraHeaders: Map<String, String> = emptyMap()
    private val debuggable by lazy {
        (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }

    private val fileChooser =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            fileCallback?.onReceiveValue(
                WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            )
            fileCallback = null
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val url = intent.getStringExtra(WebLauncher.EXTRA_URL)
        val uri = url?.let(Uri::parse)
        if (uri == null || uri.scheme != "https" || uri.host.isNullOrEmpty()) {
            finish() // только https
            return
        }
        allowedHosts += uri.host!!.lowercase()
        intent.getStringExtra(WebLauncher.EXTRA_EXTRA_HOSTS)
            ?.split(',')?.map { it.trim().lowercase() }?.filter { it.isNotEmpty() }
            ?.let(allowedHosts::addAll)

        extraHeaders = parseHeaders(intent.getStringExtra(WebLauncher.EXTRA_HEADERS))
        addExtraSchemes(intent.getStringExtra(WebLauncher.EXTRA_SCHEMES))
        WebView.setWebContentsDebuggingEnabled(debuggable)

        // Полноэкранный режим + безопасные отступы (вырез, клавиатура)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        setContentView(root)
        WindowInsetsControllerCompat(window, root).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val i = insets.getInsets(
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(i.left, i.top, i.right, i.bottom)
            insets
        }

        val wv = createWebView()
        webView = wv
        root.addView(wv, FrameLayout.LayoutParams(-1, -1))

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val current = webView
                when {
                    customView != null -> hideCustomView()
                    current != null && current.canGoBack() -> current.goBack()
                    else -> finish()
                }
            }
        })

        val saved = savedInstanceState?.getBundle(STATE_KEY)
        if (saved != null) wv.restoreState(saved) else wv.loadUrl(url, extraHeaders)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView {
        val wv = WebView(this)
        wv.setBackgroundColor(Color.BLACK)
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false // звук в слотах
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = false
            allowContentAccess = false
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, true) // игры часто грузятся в iframe с другого домена
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // Фильтруем только переходы верхнего уровня. iframe с играми других доменов не трогаем.
                if (!request.isForMainFrame) return false
                val u = request.url
                val scheme = u.scheme?.lowercase()
                return when {
                    scheme == "about" -> false
                    scheme == "https" -> if (isAllowed(u.host)) false else { openExternal(u); true }
                    scheme == "intent" -> { openIntentUri(u.toString()); true }
                    scheme != null && scheme in allowedExternalSchemes -> { openExternal(u); true }
                    else -> { logNavigation("blocked", u); true }
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                CookieManager.getInstance().flush()
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                // Рендерер упал: пересоздаём Activity, страница загрузится заново
                (view.parent as? ViewGroup)?.removeView(view)
                view.destroy()
                webView = null
                if (!isFinishing) recreate()
                return true
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            // HTML5 fullscreen (многие слоты уходят в него через JS)
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (customView != null) { callback.onCustomViewHidden(); return }
                customView = view
                customViewCallback = callback
                webView?.visibility = View.GONE
                root.addView(view, FrameLayout.LayoutParams(-1, -1))
            }

            override fun onHideCustomView() = hideCustomView()

            override fun onShowFileChooser(
                webView: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                return try {
                    fileChooser.launch(params.createIntent())
                    true
                } catch (e: ActivityNotFoundException) {
                    fileCallback = null
                    callback.onReceiveValue(null)
                    false
                }
            }
        }
        return wv
    }

    /** Принимает только валидные имена заголовков и значения без переводов строки. */
    private fun parseHeaders(json: String?): Map<String, String> {
        if (json.isNullOrEmpty()) return emptyMap()
        return try {
            val o = JSONObject(json)
            val keys = o.getJSONArray("keys")
            val values = o.getJSONArray("values")
            val result = LinkedHashMap<String, String>()
            for (i in 0 until minOf(keys.length(), values.length())) {
                val k = keys.getString(i).trim()
                val v = values.getString(i)
                if (HEADER_NAME.matches(k) && '\r' !in v && '\n' !in v) result[k] = v
            }
            result
        } catch (e: JSONException) {
            emptyMap()
        }
    }

    private fun isAllowed(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return allowedHosts.any { h == it || h.endsWith(".$it") }
    }

    private fun addExtraSchemes(raw: String?) {
        raw?.split(',')?.forEach { token ->
            val scheme = token.trim().lowercase()
            if (SCHEME_NAME.matches(scheme) && scheme !in BLOCKED_SCHEMES) {
                allowedExternalSchemes += scheme
            }
        }
    }

    private fun openExternal(uri: Uri) {
        logNavigation("external", uri)
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
            logNavigation("blocked", uri)
        }
    }

    private fun openIntentUri(url: String) {
        val parsed = Uri.parse(url)
        logNavigation("intent", parsed)
        val intent = try {
            Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
        } catch (_: URISyntaxException) {
            return
        }
        intent.addCategory(Intent.CATEGORY_BROWSABLE)
        intent.component = null
        intent.selector = null
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            val fallback = intent.getStringExtra("browser_fallback_url")?.let(Uri::parse)
            if (fallback?.scheme?.lowercase() == "https") {
                if (isAllowed(fallback.host)) webView?.loadUrl(fallback.toString())
                else openExternal(fallback)
            }
        } catch (_: SecurityException) {
            logNavigation("blocked", parsed)
        }
    }

    /** scheme://host без query и fragment, чтобы не писать токены в лог. */
    private fun logNavigation(kind: String, uri: Uri) {
        if (!debuggable) return
        Log.d(LOG_TAG, "$kind: ${uri.scheme ?: ""}://${uri.host ?: ""}")
    }

    private fun hideCustomView() {
        customView?.let { root.removeView(it) }
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        webView?.visibility = View.VISIBLE
    }

    override fun onPause() { webView?.onPause(); super.onPause() }
    override fun onResume() { super.onResume(); webView?.onResume() }

    override fun onSaveInstanceState(outState: Bundle) {
        webView?.let { w -> outState.putBundle(STATE_KEY, Bundle().also { w.saveState(it) }) }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        fileCallback?.onReceiveValue(null)
        fileCallback = null
        customViewCallback?.onCustomViewHidden()
        webView?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.stopLoading()
            it.destroy()
        }
        webView = null
        super.onDestroy()
    }

    private companion object {
        const val STATE_KEY = "webViewState"
        const val LOG_TAG = "MiniWebView"
        val HEADER_NAME = Regex("^[A-Za-z0-9_.-]+$")
        val SCHEME_NAME = Regex("^[a-z][a-z0-9+.-]*$")
        val EXTERNAL_SCHEMES = setOf("upi", "tg", "whatsapp", "mailto", "tel")
        val BLOCKED_SCHEMES = setOf(
            "file", "content", "javascript", "data", "blob",
            "http", "https", "about", "ftp", "intent", "android-app"
        )
    }
}
