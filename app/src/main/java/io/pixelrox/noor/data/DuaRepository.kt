package io.pixelrox.noor.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.pixelrox.noor.data.model.Dua
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.duaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "noor_dua",
)

/**
 * Dua & Adhkar repository. The 19 duas live in [ALL_DUAS] (DuaData.kt);
 * only the user's favourite ids are persisted, in the "noor_dua" DataStore.
 * The Bengali-script transliteration stays in Bengali in every language,
 * exactly like the web app.
 */
class DuaRepository(context: Context) {
    private val dataStore = context.applicationContext.duaDataStore

    private object Keys {
        val FAVOURITES = stringSetPreferencesKey("favourite_ids")
    }

    /** All 19 duas. */
    fun allDuas(): List<Dua> = ALL_DUAS

    /**
     * Deterministic rotation by day-of-year, so every user sees the same
     * "Dua of the Day" on a given date (also used by the Home screen).
     */
    fun duaOfTheDay(date: LocalDate): Dua {
        val duas = ALL_DUAS
        return duas[(date.dayOfYear - 1) % duas.size]
    }

    /** Duas in one category: morning / evening / quran / daily. */
    fun duasByCategory(category: String): List<Dua> =
        ALL_DUAS.filter { it.category == category }

    /** Flow of favourited dua ids. */
    fun favouriteIds(): Flow<Set<String>> =
        dataStore.data.map { prefs -> prefs[Keys.FAVOURITES].orEmpty() }

    /** Add or remove a dua from favourites. */
    suspend fun toggleFavourite(id: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.FAVOURITES].orEmpty().toMutableSet()
            if (!current.add(id)) current.remove(id)
            prefs[Keys.FAVOURITES] = current
        }
    }
}
