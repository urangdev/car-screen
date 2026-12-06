package dev.caraalink.video

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import dev.caraalink.R

/**
 * Full-screen WebView presentation shown on the head unit.
 *
 * Renders any URL (default: YouTube mobile) into the encoder's
 * VirtualDisplay. Touch events arrive via the standard View path
 * ([CarDisplay.touch] → `decorView.dispatchTouchEvent()`), so browsing
 * and video playback work from the head unit's own touchscreen.
 *
 * Layout:
 *   ┌──────────────────────────────────────────────────────┐
 *   │  ◀ Back   [url bar / title]              ↺ Refresh  │
 *   ├──────────────────────────────────────────────────────│
 *   │                                                      │
 *   │                   WebView                            │
 *   │            (m.youtube.com or any URL)                │
 *   │                                                      │
 *   └──────────────────────────────────────────────────────┘
 *
 * [onBack] is called when the driver taps ◀ Back in the toolbar.
 * It navigates WebView history first; if there is no history it
 * returns to the home launcher.
 *
 * JavaScript is enabled — required for YouTube. The WebView uses a
 * desktop User-Agent for YouTube so the full player (not the mobile
 * redirect) loads, which supports background playback better.
 *
 * DRM note: Widevine L1 is not available in a WebView on most devices,
 * so DRM-protected streams fall back to 360p. Non-DRM content (most
 * YouTube videos) plays at full resolution.
 */
class CarWebPresentation(
    context: Context,
    display: Display,
    /** Initial URL to load. Defaults to YouTube. */
    private val startUrl: String = URL_YOUTUBE,
    private val onBack: () -> Unit,
) : Presentation(context, display) {

    private var webView: WebView? = null
    private lateinit var titleBar: TextView
    private lateinit var progressBar: ProgressBar
    private val main = Handler(Looper.getMainLooper())

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(context).apply { setBackgroundColor(BG) }

        // ── toolbar ──────────────────────────────────────────────────────────
        val toolbar = buildToolbar()

        // ── progress bar (thin, below toolbar) ───────────────────────────────
        progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(TEAL)
            visibility = View.GONE
        }

        // ── WebView ───────────────────────────────────────────────────────────
        val wv = WebView(context).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = false
                displayZoomControls = false
                cacheMode = WebSettings.LOAD_DEFAULT
                // Desktop UA: YouTube mobile redirects to a limited player;
                // the desktop site gives a full-featured player that supports
                // background audio while the screen dims.
                userAgentString = UA_DESKTOP
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                javaScriptCanOpenWindowsAutomatically = true
                setSupportMultipleWindows(true)
            }
            setBackgroundColor(BG)
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    titleBar.text = view.title?.take(80) ?: url
                    progressBar.visibility = View.GONE
                }
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    // Stay in this WebView; don't open the YouTube app or a browser.
                    view.loadUrl(request.url.toString())
                    return true
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onReceivedTitle(view: WebView, title: String) {
                    titleBar.text = title.take(80)
                }
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    if (newProgress < 100) {
                        progressBar.visibility = View.VISIBLE
                        progressBar.progress = newProgress
                    } else {
                        progressBar.visibility = View.GONE
                    }
                }
            }
            loadUrl(startUrl)
        }
        webView = wv

        // ── layout ────────────────────────────────────────────────────────────
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        col.addView(toolbar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        col.addView(progressBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)))
        col.addView(wv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        root.addView(col, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
    }

    override fun onStop() {
        // Pause JS/video when the presentation is dismissed but don't destroy
        // the WebView — it may be reused if the user comes back quickly.
        webView?.onPause()
        super.onStop()
    }

    // ── toolbar ───────────────────────────────────────────────────────────────

    private fun buildToolbar(): View {
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(SURFACE)
            setPadding(dp(8), dp(0), dp(8), dp(0))
        }

        val backBtn = toolbarButton("◀") {
            val wv = webView ?: return@toolbarButton
            if (wv.canGoBack()) wv.goBack() else onBack()
        }

        titleBar = TextView(context).apply {
            text = startUrl
            textSize = 15f
            setTextColor(MUTED)
            gravity = Gravity.CENTER_VERTICAL
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = dp(12); marginEnd = dp(12) }
        }

        val refreshBtn = toolbarButton("↺") {
            webView?.reload()
        }

        val searchBtn = toolbarButton("🔍") {
            val input = android.widget.EditText(context).apply {
                hint = "Cari di YouTube..."
                setTextColor(android.graphics.Color.BLACK)
                setPadding(dp(16), dp(12), dp(16), dp(12))
            }
            val dialog = AlertDialog.Builder(context)
                .setTitle("🔍 Cari")
                .setView(input)
                .setPositiveButton("Cari") { _, _ ->
                    val q = input.text.toString().trim()
                    if (q.isNotEmpty()) webView?.loadUrl("https://m.youtube.com/results?search_query=${android.net.Uri.encode(q)}")
                }
                .setNegativeButton("Batal", null)
                .create()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
            dialog.show()
        }

        val ytBtn = toolbarButton("▶ YT") {
            webView?.loadUrl(URL_YOUTUBE)
        }

        bar.addView(backBtn)
        bar.addView(titleBar)
        bar.addView(searchBtn)
        bar.addView(ytBtn)
        bar.addView(refreshBtn)
        return bar
    }

    private fun toolbarButton(label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            textSize = 18f
            setTextColor(TEXT)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(14), dp(20), dp(14))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = dp(10).toFloat()
            }
        }

    // ── helpers ───────────────────────────────────────────────────────────────

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics,
    ).toInt()

    private companion object {
        /** YouTube mobile — optimised for touch, no sidebar clutter. */
        const val URL_YOUTUBE = "https://m.youtube.com"

        /**
         * Desktop Chrome UA: gives a richer YouTube player than the
         * mobile site, and avoids the "open in app" nag banner.
         */
        const val UA_DESKTOP =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

        val BG      = Color.parseColor("#0A0E12")
        val SURFACE = Color.parseColor("#0E1620")
        val TEAL    = Color.parseColor("#5EEAD4")
        val TEXT    = Color.parseColor("#E8F1F2")
        val MUTED   = Color.parseColor("#8AA3A8")
    }
}
