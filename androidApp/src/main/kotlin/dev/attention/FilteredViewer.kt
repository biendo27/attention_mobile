package dev.attention

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import android.widget.TextView
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.net.URI

internal fun Viewer.origins(): Set<String> {
    val domain = when (this) {
        Viewer.YOUTUBE -> "youtube.com"
        Viewer.FACEBOOK -> "facebook.com"
        Viewer.INSTAGRAM -> "instagram.com"
    }
    return setOf("https://www.$domain", "https://m.$domain", "https://$domain")
}

internal fun Viewer.allows(url: String): Boolean = runCatching {
    val parsed = URI(url)
    parsed.scheme == "https" && parsed.rawAuthority == parsed.host && "https://" + parsed.host in origins()
}.getOrDefault(false)

internal fun clearViewerData() {
    if (WebView.getCurrentWebViewPackage() == null) return
    CookieManager.getInstance().removeAllCookies(null)
    WebStorage.getInstance().deleteAllData()
}

class FilteredViewer : ComponentActivity() {
    private var browser: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val viewer = Viewer.entries.firstOrNull { it.name == intent.getStringExtra("viewer") }
            ?: return finish()
        val state = state()
        if (WebView.getCurrentWebViewPackage() == null) {
            Toast.makeText(this, state.say("Android System WebView is unavailable.",
                "Không có Android System WebView."), Toast.LENGTH_LONG).show()
            return finish()
        }
        val script = assets.open("attention.js").bufferedReader().use { it.readText() }
            .replace("__ATTENTION_LANGUAGE__", state.say("en", "vi"))
        val origins = viewer.origins().joinToString(",") { "'$it'" }
        val web = WebView(this)
        browser = web
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false)
        web.settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame || viewer.allows(request.url.toString())) return false
                Toast.makeText(view.context, state.say("External link blocked", "Đã chặn liên kết ngoài"),
                    Toast.LENGTH_SHORT).show()
                return true
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                if (!viewer.allows(url)) {
                    view.stopLoading()
                    finish()
                }
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (url == view.url && viewer.allows(url)) {
                    // Repeat the origin check in the executing document to guard against navigation races.
                    view.evaluateJavascript("if (self === top && [$origins].includes(location.origin)) {\n$script\n}", null)
                }
            }
        }
        enableEdgeToEdge()
        val style = NativeStyle(this, isDark(state))
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !style.dark
            isAppearanceLightNavigationBars = !style.dark
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(style.paper)
            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(style.dp(18), style.dp(6), style.dp(10), style.dp(6))
                addView(ImageView(context).apply { setImageResource(R.drawable.brand) }, style.dp(28), style.dp(28))
                addView(TextView(context).apply {
                    text = URI(viewer.origins().first()).host.removePrefix("www.")
                    textSize = 16f
                    typeface = style.type("inter_semibold")
                    setTextColor(style.ink)
                    setPaddingRelative(style.dp(10), 0, 0, 0)
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(Button(context).apply {
                    text = state.say("Close", "Đóng")
                    contentDescription = state.say("Close viewer", "Đóng trình xem")
                    isAllCaps = false
                    minHeight = style.dp(48)
                    typeface = style.type("inter_semibold")
                    setTextColor(style.accent)
                    background = style.rounded(style.ink and 0x00ffffff or 0x10000000, 14)
                    setOnClickListener { finish() }
                })
            })
            addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        ViewCompat.setOnApplyWindowInsetsListener(layout) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(layout)
        onBackPressedDispatcher.addCallback(this) { if (web.canGoBack()) web.goBack() else finish() }
        web.loadUrl(viewer.origins().first() + "/")
    }

    override fun onDestroy() {
        browser?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.stopLoading()
            it.clearHistory()
            it.clearCache(true)
            it.destroy()
            clearViewerData()
        }
        browser = null
        super.onDestroy()
    }
}
