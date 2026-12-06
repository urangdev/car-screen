package dev.caraalink.video

import android.app.Presentation
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dev.caraalink.R
import dev.caraalink.settings.AppSettings
import dev.caraalink.settings.CarWallpaper
import java.util.Calendar

/**
 * Full-screen home launcher shown on the head unit before any mode is selected.
 * Renders into the encoder's VirtualDisplay just like [CarStatusPresentation] and
 * [AaCarPresentation] — whatever is drawn here is what the car sees.
 *
 * Layout (landscape 1920×720):
 *
 *   ┌─────────────────────────────────────────────────────────┐
 *   │  Greeting (time-based)              clock  [Settings]   │
 *   │─────────────────────────────────────────────────────────│
 *   │                                                         │
 *   │   ┌──────────────────────┐  ┌──────────────────────┐   │
 *   │   │  🚗  Android Auto    │  │  📻  Radio Indonesia  │   │
 *   │   │  Navigasi, musik...  │  │  Streaming langsung   │   │
 *   │   └──────────────────────┘  └──────────────────────┘   │
 *   │                                                         │
 *   └─────────────────────────────────────────────────────────┘
 *
 * Touch events arrive from [CarDisplay.touch] → `decorView.dispatchTouchEvent()`.
 * Each tile is a standard [View] with [View.setOnClickListener].
 */
class CarHomePresentation(
    context: Context,
    display: Display,
    private val onOpenAa: () -> Unit,
    private val onOpenRadio: () -> Unit,
    private val onOpenSettings: () -> Unit,
    private val onOpenWeb: () -> Unit = {},
    private val onOpenSplit: () -> Unit = {},
) : Presentation(context, display) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(context).apply { setBackgroundColor(BG) }

        // ── wallpaper background (optional user photo) ───────────────────────
        val wallpaper: Bitmap? = CarWallpaper.load(context)
        if (wallpaper != null) {
            val imageView = ImageView(context).apply {
                setImageBitmap(wallpaper)
                scaleType = ImageView.ScaleType.CENTER_CROP
                // Dark gradient overlay so text and tiles remain readable
                // regardless of photo brightness.
                foreground = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        Color.argb(180, 10, 14, 18),   // top — darker for header text
                        Color.argb(120, 10, 14, 18),   // middle — tiles readable
                        Color.argb(160, 10, 14, 18),   // bottom — hint readable
                    ),
                )
            }
            root.addView(imageView, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ))
        }

        // ── header ──────────────────────────────────────────────────────────
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(48), dp(28), dp(48), dp(0))
        }
        val greeting = TextView(context).apply {
            text = greetingText()
            textSize = 26f
            setTextColor(TEXT)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val settingsBtn = iconButton("⚙", context.getString(R.string.home_car_settings)) { onOpenSettings() }

        header.addView(greeting)
        header.addView(settingsBtn)

        // ── tile row ─────────────────────────────────────────────────────────
        val tiles = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(48), dp(32), dp(48), dp(32))
        }
        val aaSubtitle  = localString(R.string.home_car_aa_subtitle, "Navigasi, musik, dan lainnya")
        val radSubtitle = localString(R.string.home_car_radio_subtitle, "Streaming langsung")
        val ytSubtitle   = localString(R.string.home_car_youtube_subtitle, "Tonton video online")
        val splitSubtitle = localString(R.string.home_car_split_subtitle, "YouTube + Maps")
        val tileBg     = if (wallpaper != null) TEAL_DIM_ALPHA else TEAL_DIM
        val tileBgCyan = if (wallpaper != null) CYAN_DIM_ALPHA else CYAN_DIM
        val tileBgRed   = if (wallpaper != null) RED_DIM_ALPHA  else RED_DIM
        val tileBgPurple = if (wallpaper != null) PURPLE_DIM_ALPHA else PURPLE_DIM
        val aaTile   = tile("🚗", localString(R.string.home_car_android_auto, "Android Auto"), aaSubtitle,   TEAL,   tileBg)       { onOpenAa()    }
        val radTile  = tile("📻", localString(R.string.home_car_radio,        "Radio"),        radSubtitle,  CYAN,   tileBgCyan)   { onOpenRadio() }
        val ytTile   = tile("▶",  localString(R.string.home_car_youtube,      "YouTube"),      ytSubtitle,   RED,    tileBgRed)    { onOpenWeb()   }
        val splitTile = tile("⊞", localString(R.string.home_car_split,        "Split"),        splitSubtitle, PURPLE, tileBgPurple) { onOpenSplit()  }

        val tileParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(24)
        }
        tiles.addView(aaTile,   tileParams)
        tiles.addView(radTile,  tileParams)
        tiles.addView(ytTile,   tileParams)
        tiles.addView(splitTile, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        // ── hint ─────────────────────────────────────────────────────────────
        val hint = TextView(context).apply {
            text = localString(R.string.home_car_tap_to_start, "Ketuk untuk mulai")
            textSize = 16f
            setTextColor(MUTED)
            gravity = Gravity.CENTER
            setPadding(dp(48), dp(0), dp(48), dp(28))
        }

        // ── assemble ─────────────────────────────────────────────────────────
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        col.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        col.addView(tiles,  LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        col.addView(hint,   LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.addView(col, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
    }

    // ── tile factory ─────────────────────────────────────────────────────────

    private fun tile(
        icon: String,
        title: String,
        subtitle: String,
        accentColor: Int,
        bgColor: Int,
        onClick: () -> Unit,
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(32), dp(32), dp(32))
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = dp(20).toFloat()
                setStroke(dp(2), accentColor.withAlpha(80))
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            // Ripple-style feedback via background state change
            foreground = rippleDrawable(accentColor)
        }

        val iconView = TextView(context).apply {
            text = icon
            textSize = 44f
            gravity = Gravity.CENTER
        }
        val titleView = TextView(context).apply {
            text = title
            textSize = 22f
            setTextColor(TEXT)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(4))
        }
        val subtitleView = TextView(context).apply {
            text = subtitle
            textSize = 15f
            setTextColor(MUTED)
            gravity = Gravity.CENTER
        }

        card.addView(iconView)
        card.addView(titleView)
        card.addView(subtitleView)
        return card
    }

    private fun iconButton(icon: String, label: String, onClick: () -> Unit): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                setColor(SURFACE)
                cornerRadius = dp(14).toFloat()
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            addView(TextView(context).apply {
                text = icon
                textSize = 22f
                gravity = Gravity.CENTER
            })
            addView(TextView(context).apply {
                text = label
                textSize = 12f
                setTextColor(MUTED)
                gravity = Gravity.CENTER
            })
        }

    // ── helpers ───────────────────────────────────────────────────────────────

    /**
     * Returns a time-appropriate greeting in the app's chosen language.
     * Reads directly from [AppSettings] so it respects the user's language
     * preference even before Android applies a locale restart.
     */
    private fun greetingText(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            hour in 5..10  -> context.getString(R.string.home_car_greeting_morning)
            hour in 11..14 -> context.getString(R.string.home_car_greeting_afternoon)
            hour in 15..18 -> context.getString(R.string.home_car_greeting_evening)
            else           -> context.getString(R.string.home_car_greeting_night)
        }
    }

    /**
     * Gets a localised string, falling back to [fallback] if the resource
     * is somehow missing (shouldn't happen but defends against a partial
     * resource file during development).
     */
    private fun localString(resId: Int, fallback: String): String =
        runCatching { context.getString(resId) }.getOrDefault(fallback)

    @Suppress("DEPRECATION")
    private fun rippleDrawable(color: Int): android.graphics.drawable.RippleDrawable? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val states = android.content.res.ColorStateList.valueOf(color.withAlpha(60))
            android.graphics.drawable.RippleDrawable(states, null, null)
        } else null

    private fun Int.withAlpha(alpha: Int): Int =
        Color.argb(alpha, Color.red(this), Color.green(this), Color.blue(this))

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics,
    ).toInt()

    // ── palette (mirrors Dash in Theme.kt) ────────────────────────────────────
    private companion object {
        val BG             = Color.parseColor("#0A0E12")
        val SURFACE        = Color.parseColor("#121A20")
        val TEAL           = Color.parseColor("#5EEAD4")
        val TEAL_DIM       = Color.parseColor("#0F2A2E")
        val TEAL_DIM_ALPHA = Color.argb(180, 15, 42, 46)
        val CYAN           = Color.parseColor("#22D3EE")
        val CYAN_DIM       = Color.parseColor("#00222A")
        val CYAN_DIM_ALPHA = Color.argb(180, 0, 34, 42)
        val RED            = Color.parseColor("#F87171")
        val RED_DIM        = Color.parseColor("#2A0A0A")
        val RED_DIM_ALPHA  = Color.argb(180, 42, 10, 10)
        val PURPLE         = Color.parseColor("#A78BFA")
        val PURPLE_DIM     = Color.parseColor("#1A0A2E")
        val PURPLE_DIM_ALPHA = Color.argb(180, 26, 10, 46)
        val TEXT           = Color.parseColor("#E8F1F2")
        val MUTED          = Color.parseColor("#8AA3A8")
    }
}
