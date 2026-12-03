package io.pixelrox.noor.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "noor_settings",
)

/**
 * All user settings, persisted with DataStore — mirroring the web app's
 * saved settings (getState / saveSettings).
 *
 * - language: one of bn, en, ar, hi, ur, id, tr, fa, ms, ha, uz, ps, so, fr
 *   (RTL for ar, ur, fa, ps — applied in MainActivity via locale config).
 * - themeMode: light / dark / auto.
 * - paletteId: teal / midnight / royal / forest / maroon.
 * - fontSizeId: s / m / l / xl.
 * - method: Aladhan calculation method id. Default 1 (Karachi — labelled
 *   "Islamic Foundation Bangladesh" in the web app).
 * - school: 0 = Shafi'i / standard (also used for Ahl-e-Hadith), 1 = Hanafi.
 * - madhab: hanafi / shafii / ahlehadith (display value; school is derived).
 * - city: display name; latitude/longitude used for times.
 * - gpsEnabled: use real-time GPS location instead of the saved city.
 * - notifyMinutes: minutes before a prayer to show the reminder.
 * - adhanEnabled / adhanVoice (1..6) / fajrAlarmMinutes: azan behaviour.
 * - numerals: "bengali" or "latin" digits in times.
 * - geminiApiKey: optional key for the Islamic AI assistant (user-entered).
 */
data class AppSettings(
    val language: String = "bn",
    val themeMode: String = "auto",
    val paletteId: String = "teal",
    val fontSizeId: String = "m",
    val method: Int = 1,
    val madhab: String = "hanafi",
    val city: String = "Dhaka",
    val latitude: Double = 23.8103,
    val longitude: Double = 90.4125,
    val gpsEnabled: Boolean = false,
    val notifyMinutes: Int = 10,
    val adhanEnabled: Boolean = true,
    val adhanVoice: Int = 1,
    val fajrAlarmMinutes: Int = 0,
    val numerals: String = "bengali",
    val geminiApiKey: String = "",
    val lastReadSurah: Int = 1,
    val lastReadAyah: Int = 1,
) {
    /** Aladhan `school` param: 0 = standard (Shafi'i, also Ahl-e-Hadith), 1 = Hanafi. */
    val school: Int get() = if (madhab == "hanafi") 1 else 0

    /** Whether the UI language is right-to-left. */
    val isRtl: Boolean get() = language in setOf("ar", "ur", "fa", "ps")
}

class SettingsRepository(context: Context) {
    private val dataStore = context.settingsDataStore

    val defaultSettings = AppSettings()

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            language = prefs[Keys.LANGUAGE] ?: "bn",
            themeMode = prefs[Keys.THEME_MODE] ?: "auto",
            paletteId = prefs[Keys.PALETTE] ?: "teal",
            fontSizeId = prefs[Keys.FONT_SIZE] ?: "m",
            method = prefs[Keys.METHOD] ?: 1,
            madhab = prefs[Keys.MADHAB] ?: "hanafi",
            city = prefs[Keys.CITY] ?: "Dhaka",
            latitude = prefs[Keys.LATITUDE] ?: 23.8103,
            longitude = prefs[Keys.LONGITUDE] ?: 90.4125,
            gpsEnabled = prefs[Keys.GPS] ?: false,
            notifyMinutes = prefs[Keys.NOTIFY_MINUTES] ?: 10,
            adhanEnabled = prefs[Keys.ADHAN_ENABLED] ?: true,
            adhanVoice = prefs[Keys.ADHAN_VOICE] ?: 1,
            fajrAlarmMinutes = prefs[Keys.FAJR_ALARM] ?: 0,
            numerals = prefs[Keys.NUMERALS] ?: "bengali",
            geminiApiKey = prefs[Keys.GEMINI_KEY] ?: "",
            lastReadSurah = prefs[Keys.LAST_SURAH] ?: 1,
            lastReadAyah = prefs[Keys.LAST_AYAH] ?: 1,
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        val current = settingsValue()
        val next = transform(current)
        dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = next.language
            prefs[Keys.THEME_MODE] = next.themeMode
            prefs[Keys.PALETTE] = next.paletteId
            prefs[Keys.FONT_SIZE] = next.fontSizeId
            prefs[Keys.METHOD] = next.method
            prefs[Keys.MADHAB] = next.madhab
            prefs[Keys.CITY] = next.city
            prefs[Keys.LATITUDE] = next.latitude
            prefs[Keys.LONGITUDE] = next.longitude
            prefs[Keys.GPS] = next.gpsEnabled
            prefs[Keys.NOTIFY_MINUTES] = next.notifyMinutes
            prefs[Keys.ADHAN_ENABLED] = next.adhanEnabled
            prefs[Keys.ADHAN_VOICE] = next.adhanVoice
            prefs[Keys.FAJR_ALARM] = next.fajrAlarmMinutes
            prefs[Keys.NUMERALS] = next.numerals
            prefs[Keys.GEMINI_KEY] = next.geminiApiKey
            prefs[Keys.LAST_SURAH] = next.lastReadSurah
            prefs[Keys.LAST_AYAH] = next.lastReadAyah
        }
    }

    /** One-shot read for alarms, widget and workers. */
    suspend fun settingsValue(): AppSettings = settings.first()

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PALETTE = stringPreferencesKey("palette")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val METHOD = intPreferencesKey("method")
        val MADHAB = stringPreferencesKey("madhab")
        val CITY = stringPreferencesKey("city")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val GPS = booleanPreferencesKey("gps_enabled")
        val NOTIFY_MINUTES = intPreferencesKey("notify_minutes")
        val ADHAN_ENABLED = booleanPreferencesKey("adhan_enabled")
        val ADHAN_VOICE = intPreferencesKey("adhan_voice")
        val FAJR_ALARM = intPreferencesKey("fajr_alarm_minutes")
        val NUMERALS = stringPreferencesKey("numerals")
        val GEMINI_KEY = stringPreferencesKey("gemini_api_key")
        val LAST_SURAH = intPreferencesKey("last_read_surah")
        val LAST_AYAH = intPreferencesKey("last_read_ayah")
    }
}
