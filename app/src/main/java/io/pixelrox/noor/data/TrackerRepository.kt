package io.pixelrox.noor.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.pixelrox.noor.data.model.DayPrayerStatus
import io.pixelrox.noor.data.model.Prayer
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

private val Context.trackerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "noor_tracker",
)

/** The five prayers tracked (Sunrise is shown in the timetable, not tracked). */
val TRACKED_PRAYERS = listOf(
    Prayer.FAJR,
    Prayer.DHUHR,
    Prayer.ASR,
    Prayer.MAGHRIB,
    Prayer.ISHA,
)

/**
 * DataStore-backed prayer tracker + qaza ledger.
 *
 * Status per prayer: 0 = missed / not yet marked, 1 = prayed on time,
 * 2 = made up as qada.
 *
 * Qaza auto-add: when a day rolls over with a prayer still at 0, one prayer
 * is added to what is owed for that prayer. This is done lazily on read
 * ([settlePastDays]) and by [DailyRefreshWorker] — never for days before the
 * app was first used (the ledger starts settled at "yesterday" on first run,
 * so installing the app does not create a backlog of owed prayers).
 *
 * A day counts as "done" for streaks / percentages when all five prayers
 * are 1 (prayed) or 2 (made up). Note this differs slightly from
 * [DayPrayerStatus.isFullDay], which only counts status 1.
 */
class TrackerRepository(context: Context) {
    private val dataStore = context.applicationContext.trackerDataStore

    private fun dayKey(date: LocalDate, prayer: Prayer) =
        intPreferencesKey("day:${date}:${prayer.key}")

    private fun qazaKey(prayer: Prayer) = intPreferencesKey("qaza:${prayer.key}")

    private val settledUntilKey = stringPreferencesKey("settled_until")

    private fun statusOf(prefs: Preferences, date: LocalDate, prayer: Prayer): Int =
        prefs[dayKey(date, prayer)] ?: 0

    private fun toStatus(prefs: Preferences, date: LocalDate): DayPrayerStatus =
        DayPrayerStatus(
            date = date,
            fajr = statusOf(prefs, date, Prayer.FAJR),
            dhuhr = statusOf(prefs, date, Prayer.DHUHR),
            asr = statusOf(prefs, date, Prayer.ASR),
            maghrib = statusOf(prefs, date, Prayer.MAGHRIB),
            isha = statusOf(prefs, date, Prayer.ISHA),
        )

    private fun isDone(status: DayPrayerStatus): Boolean =
        listOf(status.fajr, status.dhuhr, status.asr, status.maghrib, status.isha)
            .all { it == 1 || it == 2 }

    private fun doneCount(status: DayPrayerStatus): Int =
        listOf(status.fajr, status.dhuhr, status.asr, status.maghrib, status.isha)
            .count { it == 1 || it == 2 }

    /**
     * Settle every day up to yesterday that has not been settled yet: each
     * prayer still at 0 becomes one owed qaza prayer. Runs inside one edit.
     */
    suspend fun settlePastDays() {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val prefs = dataStore.data.first()
        val settledUntil = prefs[settledUntilKey]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: yesterday // first run: nothing before install is owed
        if (!settledUntil.isBefore(yesterday)) {
            // Still record the marker on first run so the next call is cheap.
            if (prefs[settledUntilKey] == null) {
                dataStore.edit { it[settledUntilKey] = yesterday.toString() }
            }
            return
        }
        dataStore.edit { edit ->
            var date = settledUntil.plusDays(1)
            while (!date.isAfter(yesterday)) {
                for (prayer in TRACKED_PRAYERS) {
                    if ((edit[dayKey(date, prayer)] ?: prefs[dayKey(date, prayer)] ?: 0) == 0) {
                        val key = qazaKey(prayer)
                        edit[key] = (edit[key] ?: prefs[key] ?: 0) + 1
                    }
                }
                date = date.plusDays(1)
            }
            edit[settledUntilKey] = yesterday.toString()
        }
    }

    suspend fun getStatus(date: LocalDate): DayPrayerStatus {
        settlePastDays()
        return toStatus(dataStore.data.first(), date)
    }

    /**
     * Mark one prayer. Tapping "made up" (status 2) also clears one owed
     * qaza prayer of the same kind, if any is owed — the prayer has now
     * been performed.
     */
    suspend fun setPrayer(date: LocalDate, prayer: Prayer, status: Int) {
        require(status in 0..2) { "status must be 0 (missed), 1 (prayed) or 2 (made up)" }
        dataStore.edit { prefs ->
            val old = prefs[dayKey(date, prayer)] ?: 0
            prefs[dayKey(date, prayer)] = status
            if (status == 2 && old != 2) {
                val key = qazaKey(prayer)
                val owed = prefs[key] ?: 0
                if (owed > 0) prefs[key] = owed - 1
            }
        }
    }

    /** All days of a month, updating live as the user marks prayers. */
    fun observeMonth(year: Int, month: Int): Flow<List<DayPrayerStatus>> = flow {
        settlePastDays()
        val days = YearMonth.of(year, month).let { ym ->
            (1..ym.lengthOfMonth()).map { LocalDate.of(year, month, it) }
        }
        emitAll(
            dataStore.data.map { prefs -> days.map { toStatus(prefs, it) } },
        )
    }

    /**
     * Live map of owed qaza prayers per prayer (only entries > 0 are shown by the UI).
     * Settles past days first, so opening the ledger straight after
     * midnight — or straight from the Home screen — shows the prayers
     * that just became owed. (Before this fix the ledger never settled
     * on its own: it only updated when the tracker screen happened to
     * open first, so it looked out of sync with the tracker.)
     */
    fun observeQaza(): Flow<Map<Prayer, Int>> = flow {
        settlePastDays()
        emitAll(
            dataStore.data.map { prefs ->
                TRACKED_PRAYERS.associateWith { prefs[qazaKey(it)] ?: 0 }
            },
        )
    }

    /**
     * Add one owed qaza prayer of this kind by hand — for prayers missed
     * before the app was installed, or on days that were never tracked.
     * The tracker can only clear what is owed (marking a prayer "made
     * up"); this is the way to put a missed prayer into the ledger.
     */
    suspend fun addQaza(prayer: Prayer) {
        dataStore.edit { prefs ->
            val key = qazaKey(prayer)
            prefs[key] = (prefs[key] ?: 0) + 1
        }
    }

    /** Consecutive fully-done days, ending today if today is done, else yesterday. */
    suspend fun currentStreak(): Int {
        settlePastDays()
        val prefs = dataStore.data.first()
        var streak = 0
        var date = LocalDate.now()
        if (!isDone(toStatus(prefs, date))) date = date.minusDays(1)
        while (streak < 365 && isDone(toStatus(prefs, date))) {
            streak++
            date = date.minusDays(1)
        }
        return streak
    }

    /**
     * Percentage of prayers done so far this month: done prayers /
     * (elapsed days x 5). For the current month only days up to today count;
     * for a past month the whole month counts.
     */
    suspend fun monthlyPercentage(year: Int, month: Int): Float {
        settlePastDays()
        val prefs = dataStore.data.first()
        val ym = YearMonth.of(year, month)
        val today = LocalDate.now()
        val lastDay = if (ym.year == today.year && ym.monthValue == today.monthValue) {
            today.dayOfMonth
        } else {
            ym.lengthOfMonth()
        }
        var done = 0
        for (day in 1..lastDay) {
            done += doneCount(toStatus(prefs, LocalDate.of(year, month, day)))
        }
        val total = lastDay * TRACKED_PRAYERS.size
        return if (total == 0) 0f else done.toFloat() / total.toFloat() * 100f
    }

    /** Snapshot of owed qaza prayers (settles past days first). */
    suspend fun qazaOwed(): Map<Prayer, Int> {
        settlePastDays()
        val prefs = dataStore.data.first()
        return TRACKED_PRAYERS.associateWith { prefs[qazaKey(it)] ?: 0 }
    }

    /** One qaza prayer of this kind has been made up: clear one owed. */
    suspend fun markQadaMadeUp(prayer: Prayer) {
        dataStore.edit { prefs ->
            val key = qazaKey(prayer)
            val owed = prefs[key] ?: 0
            if (owed > 0) prefs[key] = owed - 1
        }
    }
}
