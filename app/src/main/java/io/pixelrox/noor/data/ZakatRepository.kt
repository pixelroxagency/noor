package io.pixelrox.noor.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.pixelrox.noor.data.model.ZakatRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.zakatDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "noor_zakat",
)

/**
 * Zakat calculator + history.
 *
 * Nisab: 87.48 g of gold or 612.36 g of silver (the lower of the two values
 * is used, as in the web app). Zakat is 2.5% of net assets when net assets
 * reach the nisab, otherwise 0. Gold/silver prices are entered by the user
 * per gram — NO live price is fetched.
 *
 * History is stored in a DataStore file "noor_zakat" as one delimited
 * string per record (no extra serialisation dependency).
 */
class ZakatRepository(context: Context) {
    private val dataStore = context.zakatDataStore

    companion object {
        const val GOLD_NISAB_GRAMS = 87.48
        const val SILVER_NISAB_GRAMS = 612.36
        const val ZAKAT_RATE = 0.025
        private const val MAX_HISTORY = 50
    }

    val history: Flow<List<ZakatRecord>> = dataStore.data
        // A damaged history file must show an empty list, never crash
        // the screen (or the Calculate tap that writes to it).
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            (prefs[Keys.RECORDS].orEmpty())
                .mapNotNull { parse(it) }
                .sortedByDescending { it.timestampMillis }
        }

    fun history(): Flow<List<ZakatRecord>> = history

    /**
     * Calculates zakat for the given assets, saves the result to history
     * and returns the saved record.
     */
    suspend fun calculate(
        cash: Double,
        goldGrams: Double,
        silverGrams: Double,
        goldPrice: Double,
        silverPrice: Double,
    ): ZakatRecord {
        val totalAssets = cash + goldGrams * goldPrice + silverGrams * silverPrice
        val nisab = minOf(GOLD_NISAB_GRAMS * goldPrice, SILVER_NISAB_GRAMS * silverPrice)
        val due = if (totalAssets >= nisab && nisab > 0) totalAssets * ZAKAT_RATE else 0.0
        val record = ZakatRecord(
            id = System.currentTimeMillis(),
            timestampMillis = System.currentTimeMillis(),
            cash = cash,
            goldGrams = goldGrams,
            silverGrams = silverGrams,
            goldPricePerGram = goldPrice,
            silverPricePerGram = silverPrice,
            zakatDue = due,
        )
        dataStore.edit { prefs ->
            val updated = (prefs[Keys.RECORDS].orEmpty() + encode(record))
                .takeLast(MAX_HISTORY)
            prefs[Keys.RECORDS] = updated.toSet()
        }
        return record
    }

    suspend fun deleteRecord(id: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.RECORDS] =
                prefs[Keys.RECORDS].orEmpty().filterNot { parse(it)?.id == id }.toSet()
        }
    }

    /** Nisab value (currency) for the given per-gram prices. */
    fun nisabValue(goldPrice: Double, silverPrice: Double): Double =
        minOf(GOLD_NISAB_GRAMS * goldPrice, SILVER_NISAB_GRAMS * silverPrice)

    private fun encode(r: ZakatRecord): String = listOf(
        r.id, r.timestampMillis, r.cash, r.goldGrams, r.silverGrams,
        r.goldPricePerGram, r.silverPricePerGram, r.zakatDue,
    ).joinToString("|")

    private fun parse(raw: String): ZakatRecord? {
        val p = raw.split("|")
        if (p.size != 8) return null
        return try {
            ZakatRecord(
                id = p[0].toLong(),
                timestampMillis = p[1].toLong(),
                cash = p[2].toDouble(),
                goldGrams = p[3].toDouble(),
                silverGrams = p[4].toDouble(),
                goldPricePerGram = p[5].toDouble(),
                silverPricePerGram = p[6].toDouble(),
                zakatDue = p[7].toDouble(),
            )
        } catch (_: NumberFormatException) {
            null
        }
    }

    private object Keys {
        val RECORDS = stringSetPreferencesKey("zakat_records")
    }
}
