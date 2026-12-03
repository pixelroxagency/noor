package io.pixelrox.noor.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tasbihDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "noor_tasbih",
)

/** One dhikr that can be counted on the Tasbih screen. */
data class Dhikr(
    val id: String,
    val arabic: String,
    val transliteration: String,
)

/**
 * Tasbih (Zikir) counters, persisted in the "noor_tasbih" DataStore.
 * Counts belong to the current day: when the stored date is not today the
 * counts read back as zero and the next tap starts a fresh day.
 */
class TasbihRepository(context: Context) {
    private val dataStore = context.applicationContext.tasbihDataStore

    companion object {
        val DHIKRS = listOf(
            Dhikr("subhanallah", "سُبْحَانَ اللَّهِ", "SubhanAllah"),
            Dhikr("alhamdulillah", "الْحَمْدُ لِلَّهِ", "Alhamdulillah"),
            Dhikr("allahu_akbar", "اللَّهُ أَكْبَرُ", "Allahu Akbar"),
            Dhikr("la_ilaha", "لَا إِلَهَ إِلَّا اللَّهُ", "La ilaha illallah"),
            Dhikr("astaghfirullah", "أَسْتَغْفِرُ اللَّهَ", "Astaghfirullah"),
            Dhikr("subhanallahi_wa_bihamdihi", "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ", "SubhanAllahi wa bihamdihi"),
            Dhikr("la_hawla", "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ", "La hawla wa la quwwata illa billah"),
            Dhikr("salawat", "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ", "Allahumma salli ala Muhammad"),
        )

        /** Default target for one sitting (a full tasbih round = 100). */
        const val DEFAULT_TARGET = 100
    }

    private object Keys {
        val DATE = stringPreferencesKey("date")
        fun countKey(dhikr: String) = intPreferencesKey("count_$dhikr")
    }

    private fun todayKey(): String = LocalDate.now().toString()

    /** Today's counts per dhikr id (zero for any dhikr never tapped today). */
    fun counts(): Flow<Map<String, Int>> =
        dataStore.data.map { prefs ->
            val today = todayKey()
            if (prefs[Keys.DATE] != today) {
                DHIKRS.associate { it.id to 0 }
            } else {
                DHIKRS.associate { it.id to (prefs[Keys.countKey(it.id)] ?: 0) }
            }
        }

    /** Add one to a dhikr's count for today. */
    suspend fun increment(dhikr: String) {
        val today = todayKey()
        dataStore.edit { prefs ->
            if (prefs[Keys.DATE] != today) {
                // New day: start fresh.
                DHIKRS.forEach { prefs[Keys.countKey(it.id)] = 0 }
                prefs[Keys.DATE] = today
            }
            val key = Keys.countKey(dhikr)
            prefs[key] = (prefs[key] ?: 0) + 1
        }
    }

    /** Reset one dhikr's count for today back to zero. */
    suspend fun reset(dhikr: String) {
        dataStore.edit { prefs ->
            prefs[Keys.countKey(dhikr)] = 0
        }
    }

    /** Total taps across all dhikrs today. */
    suspend fun todayTotal(): Int = counts().first().values.sum()
}
