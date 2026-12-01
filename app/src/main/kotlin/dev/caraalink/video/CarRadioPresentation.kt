package dev.caraalink.video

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
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import dev.caraalink.R
import dev.caraalink.radio.Genre
import dev.caraalink.radio.RadioPlayer
import dev.caraalink.radio.RadioStation
import dev.caraalink.radio.RadioStations

/**
 * Full-screen radio player shown on the head unit.
 *
 * Layout (landscape 1920×720):
 *
 *   ┌──────────────────────────────────────────────────────────────┐
 *   │  ◀  Radio Indonesia                        [now playing...]  │
 *   │──────────────────────────────────────────────────────────────│
 *   │                   │                                          │
 *   │  NASIONAL         │  ● RRI Pro 1 Jakarta     91.2 FM  ▶     │
 *   │  BERITA           │    RRI Pro 2 Jakarta     105.0 FM       │
 *   │  POP              │    RRI NET               Online         │
 *   │  ROCK      ◄─────│    Elshinta              90.0 FM        │
 *   │  DANGDUT          │    Prambors              102.2 FM       │
 *   │  TALK             │    …                                     │
 *   │                   │                                          │
 *   │──────────────────────────────────────────────────────────────│
 *   │   [◀◀ Prev]   [▶/⏸ Play/Pause]   [▶▶ Next]                 │
 *   └──────────────────────────────────────────────────────────────┘
 *
 * [player] is shared with [CarSession] so it keeps playing when the user
 * switches back to the home screen. Touch events arrive via the standard
 * View path (decorView.dispatchTouchEvent from [CarDisplay.touch]).
 */
class CarRadioPresentation(
    context: Context,
    display: Display,
    private val player: RadioPlayer,
    private val onBack: () -> Unit,
) : Presentation(context, display) {

    private val main = Handler(Looper.getMainLooper())
    private var selectedGenre: Genre = Genre.NATIONAL
    private var stationRows = mutableListOf<Pair<RadioStation, View>>()
    private var genreButtons = mutableListOf<Pair<Genre, View>>()
    private lateinit var stationListLayout: LinearLayout
    private lateinit var nowPlayingLabel: TextView
    private lateinit var playPauseButton: TextView
    private lateinit var bufferingSpinner: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(context).apply { setBackgroundColor(BG) }
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        // ── header ──────────────────────────────────────────────────────────
        col.addView(buildHeader(), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // ── divider ──────────────────────────────────────────────────────────
        col.addView(divider(), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))

        // ── body (genre sidebar + station list) ──────────────────────────────
        col.addView(buildBody(), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // ── divider ──────────────────────────────────────────────────────────
        col.addView(divider(), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))

        // ── playback controls ────────────────────────────────────────────────
        col.addView(buildControls(), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.addView(col, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        setContentView(root)

        // Wire player state → UI updates
        player.onStateChanged = { main.post { refreshPlaybackUi() } }
        refreshPlaybackUi()
        showGenre(selectedGenre)
    }

    override fun onStop() {
        // Presentation is being dismissed but player keeps running.
        player.onStateChanged = null
        super.onStop()
    }

    // ── header ───────────────────────────────────────────────────────────────

    private fun buildHeader(): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(32), dp(20), dp(32), dp(20))
        }
        val backBtn = textButton("◀  ${context.getString(R.string.home_car_radio)}", TEXT) { onBack() }
        nowPlayingLabel = TextView(context).apply {
            text = ""
            textSize = 15f
            setTextColor(TEAL)
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = dp(24) }
        }
        bufferingSpinner = ProgressBar(context).apply {
            indeterminateTintList = android.content.res.ColorStateList.valueOf(TEAL)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginStart = dp(12) }
        }
        row.addView(backBtn)
        row.addView(nowPlayingLabel)
        row.addView(bufferingSpinner)
        return row
    }

    // ── body ─────────────────────────────────────────────────────────────────

    private fun buildBody(): View {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }

        // Genre sidebar
        val sidebarScroll = ScrollView(context).apply { isVerticalScrollBarEnabled = false }
        val sidebar = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setBackgroundColor(SURFACE)
        }
        Genre.values().forEach { genre ->
            val btn = genreButton(genre)
            genreButtons.add(genre to btn)
            sidebar.addView(btn, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        sidebarScroll.addView(sidebar)

        // Station list
        val listScroll = ScrollView(context)
        stationListLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(24), dp(8))
        }
        listScroll.addView(stationListLayout)

        row.addView(sidebarScroll, LinearLayout.LayoutParams(dp(200), ViewGroup.LayoutParams.MATCH_PARENT))
        row.addView(dividerVertical(), LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT))
        row.addView(listScroll, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        return row
    }

    private fun genreButton(genre: Genre): View = TextView(context).apply {
        text = genreLabel(genre)
        textSize = 16f
        setTextColor(MUTED)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(16), dp(14), dp(16), dp(14))
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        isClickable = true
        isFocusable = true
        setOnClickListener { showGenre(genre) }
    }

    private fun showGenre(genre: Genre) {
        selectedGenre = genre
        // Update sidebar highlight
        genreButtons.forEach { (g, v) ->
            (v as TextView).setTextColor(if (g == genre) TEAL else MUTED)
            v.background = if (g == genre) {
                GradientDrawable().apply { setColor(TEAL_DIM); cornerRadius = dp(8).toFloat() }
            } else null
        }
        // Rebuild station list
        stationListLayout.removeAllViews()
        stationRows.clear()
        RadioStations.byGenre(genre).forEach { station ->
            val row = stationRow(station)
            stationRows.add(station to row)
            stationListLayout.addView(row, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        refreshPlaybackUi()
    }

    private fun stationRow(station: RadioStation): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            isClickable = true
            isFocusable = true
            setOnClickListener { onStationTap(station) }
        }
        val name = TextView(context).apply {
            text = station.name
            textSize = 18f
            setTextColor(TEXT)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val freq = TextView(context).apply {
            text = station.frequency
            textSize = 14f
            setTextColor(MUTED)
            gravity = Gravity.END
        }
        row.addView(name)
        row.addView(freq)
        return row
    }

    private fun onStationTap(station: RadioStation) {
        val current = player.currentStation
        if (current?.id == station.id && player.isPlaying) {
            player.pause()
        } else {
            player.play(station)
        }
    }

    // ── playback controls ────────────────────────────────────────────────────

    private fun buildControls(): View {
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(16), dp(32), dp(16))
        }
        val prevBtn = textButton("◀◀  Prev", MUTED) { playRelative(-1) }
        playPauseButton = TextView(context).apply {
            text = "▶  Play"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(48), dp(16), dp(48), dp(16))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(BRAND); cornerRadius = dp(40).toFloat() }
            isClickable = true
            isFocusable = true
            setOnClickListener { togglePlay() }
        }
        val nextBtn = textButton("Next  ▶▶", MUTED) { playRelative(+1) }
        bar.addView(prevBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(32) })
        bar.addView(playPauseButton)
        bar.addView(nextBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(32) })
        return bar
    }

    private fun togglePlay() {
        if (player.isPlaying) {
            player.pause()
        } else if (player.currentStation != null) {
            player.resume()
        } else {
            // Nothing selected yet — play first station in current genre
            RadioStations.byGenre(selectedGenre).firstOrNull()?.let { player.play(it) }
        }
    }

    private fun playRelative(delta: Int) {
        val list = RadioStations.byGenre(selectedGenre)
        if (list.isEmpty()) return
        val current = player.currentStation
        val idx = list.indexOfFirst { it.id == current?.id }
        val next = list[(idx + delta).coerceIn(0, list.size - 1)]
        player.play(next)
        // Switch genre sidebar if next station is in a different genre
        if (next.genre != selectedGenre) showGenre(next.genre)
    }

    // ── state refresh ────────────────────────────────────────────────────────

    private fun refreshPlaybackUi() {
        val station = player.currentStation
        val playing = player.isPlaying
        val buffering = player.isBuffering
        val error = player.errorMessage

        // Now-playing label
        nowPlayingLabel.text = when {
            error != null       -> "⚠ ${error.take(60)}"
            buffering           -> station?.name ?: ""
            playing && station != null -> "▶  ${station.name}"
            station != null     -> "⏸  ${station.name}"
            else                -> ""
        }

        // Spinner
        bufferingSpinner.visibility = if (buffering) View.VISIBLE else View.GONE

        // Play/pause button label
        playPauseButton.text = if (playing) "⏸  Pause" else "▶  Play"

        // Highlight the active row
        stationRows.forEach { (s, row) ->
            val active = s.id == station?.id
            row.background = if (active) {
                GradientDrawable().apply { setColor(TEAL_DIM); cornerRadius = dp(10).toFloat() }
            } else null
            val nameView = (row as LinearLayout).getChildAt(0) as? TextView
            nameView?.setTextColor(if (active) TEAL else TEXT)
        }
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private fun genreLabel(genre: Genre): String = when (genre) {
        Genre.NATIONAL -> "🇮🇩  Nasional"
        Genre.NEWS     -> "📰  Berita"
        Genre.POP      -> "🎵  Pop / Hits"
        Genre.ROCK     -> "🎸  Rock"
        Genre.DANGDUT  -> "🥁  Dangdut"
        Genre.TALK     -> "🎙  Talk"
    }

    private fun textButton(label: String, color: Int, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            textSize = 17f
            setTextColor(color)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(20), dp(14), dp(20), dp(14))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

    private fun divider(): View = View(context).apply { setBackgroundColor(BORDER) }
    private fun dividerVertical(): View = View(context).apply { setBackgroundColor(BORDER) }

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics,
    ).toInt()

    private companion object {
        val BG      = Color.parseColor("#0A0E12")
        val SURFACE = Color.parseColor("#0E1620")
        val TEAL    = Color.parseColor("#5EEAD4")
        val TEAL_DIM= Color.parseColor("#0F2A2E")
        val BRAND   = Color.parseColor("#0D9488")
        val TEXT    = Color.parseColor("#E8F1F2")
        val MUTED   = Color.parseColor("#8AA3A8")
        val BORDER  = Color.parseColor("#1D2A31")
    }
}
