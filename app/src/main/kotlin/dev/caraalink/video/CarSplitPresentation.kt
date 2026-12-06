package dev.caraalink.video

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

/**
 * Split-screen: YouTube (left) + OpenStreetMap (right).
 * Both panels have a 🔍 search button that shows an AlertDialog input
 * so the phone keyboard can be used from the head unit.
 */
class CarSplitPresentation(
    context: Context,
    display: Display,
    private val onBack: () -> Unit,
) : Presentation(context, display) {

    private var ytWebView: WebView? = null
    private var mapsWebView: WebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(BG)
        }

        val divider = View(context).apply { setBackgroundColor(DIVIDER) }

        val ytPanel   = buildPanel(URL_YOUTUBE, "▶ YT",  UA_DESKTOP, ::searchYoutube) { ytWebView   = it }
        val mapsPanel = buildPanel(URL_MAPS,    "🗺 OSM", UA_MOBILE,  ::searchMaps)    { mapsWebView = it }

        root.addView(ytPanel,   LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        root.addView(divider,   LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(mapsPanel, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        setContentView(root)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildPanel(
        startUrl: String,
        shortcutLabel: String,
        ua: String,
        onSearch: (String) -> Unit,
        onReady: (WebView) -> Unit,
    ): View {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        val titleBar = TextView(context).apply {
            text = startUrl
            textSize = 13f
            setTextColor(MUTED)
            gravity = Gravity.CENTER_VERTICAL
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = dp(10); marginEnd = dp(10) }
        }

        val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = android.content.res.ColorStateList.valueOf(TEAL)
            visibility = View.GONE
        }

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
                userAgentString = ua
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            setBackgroundColor(BG)
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    titleBar.text = view.title?.take(60) ?: url
                    progress.visibility = View.GONE
                }
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    view.loadUrl(request.url.toString())
                    return true
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onReceivedTitle(view: WebView, title: String) { titleBar.text = title.take(60) }
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    if (newProgress < 100) { progress.visibility = View.VISIBLE; progress.progress = newProgress }
                    else progress.visibility = View.GONE
                }
            }
            loadUrl(startUrl)
        }
        onReady(wv)

        val toolbar = buildToolbar(titleBar, shortcutLabel, startUrl, wv, onSearch)
        col.addView(toolbar,  LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        col.addView(progress, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)))
        col.addView(wv,       LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return col
    }

    private fun buildToolbar(
        titleBar: TextView,
        shortcutLabel: String,
        homeUrl: String,
        wv: WebView,
        onSearch: (String) -> Unit,
    ): View {
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(SURFACE)
            setPadding(dp(4), 0, dp(4), 0)
        }
        bar.addView(toolbarButton("◀") { if (wv.canGoBack()) wv.goBack() else onBack() })
        bar.addView(titleBar)
        bar.addView(toolbarButton("🔍") { showSearchDialog(onSearch) })
        bar.addView(toolbarButton(shortcutLabel) { wv.loadUrl(homeUrl) })
        bar.addView(toolbarButton("↺") { wv.reload() })
        return bar
    }

    private fun showSearchDialog(onSearch: (String) -> Unit) {
        val input = EditText(context).apply {
            hint = "Cari..."
            setTextColor(Color.BLACK)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val dialog = AlertDialog.Builder(context)
            .setTitle("🔍 Cari")
            .setView(input)
            .setPositiveButton("Cari") { _, _ -> onSearch(input.text.toString().trim()) }
            .setNegativeButton("Batal", null)
            .create()
        // Show keyboard automatically
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialog.show()
    }

    private fun searchYoutube(query: String) {
        if (query.isEmpty()) return
        val url = "https://m.youtube.com/results?search_query=${android.net.Uri.encode(query)}"
        ytWebView?.loadUrl(url)
    }

    private fun searchMaps(query: String) {
        if (query.isEmpty()) return
        val url = "https://www.openstreetmap.org/search?query=${android.net.Uri.encode(query)}"
        mapsWebView?.loadUrl(url)
    }

    private fun toolbarButton(label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            textSize = 16f
            setTextColor(TEXT)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(12), dp(14), dp(12))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = dp(8).toFloat()
            }
        }

    override fun onStop() {
        ytWebView?.onPause()
        mapsWebView?.onPause()
        super.onStop()
    }

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics,
    ).toInt()

    private companion object {
        const val URL_YOUTUBE = "https://m.youtube.com"
        const val URL_MAPS    = "https://www.openstreetmap.org"
        const val UA_DESKTOP  = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        const val UA_MOBILE   = "Mozilla/5.0 (Linux; Android 12; Pixel 6) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

        val BG      = Color.parseColor("#0A0E12")
        val SURFACE = Color.parseColor("#0E1620")
        val TEAL    = Color.parseColor("#5EEAD4")
        val TEXT    = Color.parseColor("#E8F1F2")
        val MUTED   = Color.parseColor("#8AA3A8")
        val DIVIDER = Color.parseColor("#1E2D35")
    }
}
