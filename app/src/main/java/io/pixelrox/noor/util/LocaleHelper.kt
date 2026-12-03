package io.pixelrox.noor.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Applies the user's chosen UI language to a [Context].
 *
 * The language lives in SettingsRepository (DataStore). MainActivity applies
 * it in attachBaseContext so resources resolve in that locale, and recreates
 * when the language changes. Android falls back to the default (English)
 * values for any string not yet translated into the chosen locale.
 *
 * RTL locales (ar, ur, fa, ps) get layout direction from the locale;
 * the manifest already sets android:supportsRtl="true".
 */
object LocaleHelper {

    fun localeFor(code: String): Locale = when (code) {
        "bn" -> Locale("bn")
        "ar" -> Locale("ar")
        "hi" -> Locale("hi")
        "ur" -> Locale("ur")
        "id" -> Locale("id")
        "tr" -> Locale("tr")
        "fa" -> Locale("fa")
        "ms" -> Locale("ms")
        "ha" -> Locale("ha")
        "uz" -> Locale("uz")
        "ps" -> Locale("ps")
        "so" -> Locale("so")
        "fr" -> Locale("fr")
        else -> Locale("en")
    }

    fun applyLocale(context: Context, languageCode: String): Context {
        val locale = localeFor(languageCode)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }
}
