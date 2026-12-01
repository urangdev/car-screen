package dev.caraalink.settings

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import java.util.Locale

/**
 * Applies the user's chosen language ([AppSettings.appLanguage]) to a
 * [Context] at app startup and on each Activity creation.
 *
 * Usage:
 *   - In [Application.attachBaseContext]: wrap with [wrap]
 *   - In each Activity's [Activity.attachBaseContext]: wrap with [wrap]
 *
 * Android stores the locale in the wrapped Context's configuration, so both
 * the Application and each Activity need to be wrapped — the Activity's own
 * Resources are what Compose and Views read at layout/measure time.
 */
object LocaleHelper {

    /**
     * Returns a new [Context] whose [Configuration] reflects the saved
     * language setting. If the saved language is SYSTEM (null tag), returns
     * [base] unchanged.
     */
    fun wrap(base: Context): Context {
        val tag = AppSettings.appLanguageTag(base) ?: return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
