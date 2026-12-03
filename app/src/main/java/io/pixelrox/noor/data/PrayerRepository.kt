package io.pixelrox.noor.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import io.pixelrox.noor.data.api.AladhanService
import io.pixelrox.noor.data.api.toPrayerDay
import io.pixelrox.noor.data.model.ForbiddenWindow
import io.pixelrox.noor.data.model.PrayerDay
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Prayer-times repository (Aladhan).
 *
 * Offline-first, in this order for every month:
 * 1. Disk cache — a month downloaded once is stored under filesDir and
 *    returned instantly with no internet, for as long as the location,
 *    method and madhab stay the same. [prefetchYear] downloads the whole
 *    current year in the background on app start, so after the first
 *    online launch all 12 months are on the device.
 * 2. Aladhan online (30 s timeout) — the downloaded month is saved to
 *    the disk cache before it is returned.
 * 3. [PrayerCalculator] — the times are computed on the device itself
 *    (verified within 1 minute of Aladhan for Dhaka, method 1, Hanafi).
 *    This is what makes the monthly timetable and the Hijri calendar
 *    work at install time with no internet at all; the Hijri day from
 *    this path is tabular and can differ from Aladhan's by 0–2 days.
 *
 * Forbidden windows (labelled approximate in the UI, Sahih Muslim 831 /
 * Bukhari 581):
 * - Sunrise: sunrise .. sunrise + 20 min
 * - Zenith (zawal): Dhuhr - 5 min .. Dhuhr
 * - Sunset: Maghrib - 20 min .. Maghrib
 */
class PrayerRepository(
    private val api: AladhanService,
    private val settings: SettingsRepository,
    private val cacheDir: File,
) {
    private val dayFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    private val cache = mutableMapOf<LocalDate, PrayerDay>()
    private val gson = Gson()

    /** One JSON row per cached day (Gson cannot serialise LocalDate directly). */
    private data class CachedDay(
        val date: String, // yyyy-MM-dd
        val fajr: String,
        val sunrise: String,
        val dhuhr: String,
        val asr: String,
        val maghrib: String,
        val isha: String,
        val hijriDay: Int,
        val hijriMonthEn: String,
        val hijriMonthAr: String,
        val hijriYear: Int,
        val hijriWeekdayEn: String,
        val hijriWeekdayAr: String,
    )

    private fun monthDir(): File = File(cacheDir, "prayer_months").apply { mkdirs() }

    private fun cacheFile(
        year: Int,
        month: Int,
        latitude: Double,
        longitude: Double,
        method: Int,
        school: Int,
    ): File {
        val name = "%04d-%02d_lat%.4f_lon%.4f_m%d_s%d.json".format(
            year, month, latitude, longitude, method, school,
        )
        return File(monthDir(), name)
    }

    private fun readMonthCache(file: File): List<PrayerDay>? = runCatching {
        if (!file.exists()) return null
        val type = object : TypeToken<List<CachedDay>>() {}.type
        val rows: List<CachedDay> = gson.fromJson(file.readText(), type) ?: return null
        if (rows.isEmpty()) return null
        rows.map { r ->
            PrayerDay(
                date = LocalDate.parse(r.date),
                fajr = r.fajr, sunrise = r.sunrise, dhuhr = r.dhuhr, asr = r.asr,
                maghrib = r.maghrib, isha = r.isha, hijriDay = r.hijriDay,
                hijriMonthEn = r.hijriMonthEn, hijriMonthAr = r.hijriMonthAr,
                hijriYear = r.hijriYear, hijriWeekdayEn = r.hijriWeekdayEn,
                hijriWeekdayAr = r.hijriWeekdayAr,
            )
        }
    }.getOrNull()

    private fun writeMonthCache(file: File, days: List<PrayerDay>) {
        runCatching {
            val rows = days.map { d ->
                CachedDay(
                    date = d.date.toString(), fajr = d.fajr, sunrise = d.sunrise,
                    dhuhr = d.dhuhr, asr = d.asr, maghrib = d.maghrib, isha = d.isha,
                    hijriDay = d.hijriDay, hijriMonthEn = d.hijriMonthEn,
                    hijriMonthAr = d.hijriMonthAr, hijriYear = d.hijriYear,
                    hijriWeekdayEn = d.hijriWeekdayEn, hijriWeekdayAr = d.hijriWeekdayAr,
                )
            }
            file.writeText(gson.toJson(rows))
        }
    }

    suspend fun getDay(date: LocalDate): PrayerDay {
        cache[date]?.let { return it }
        // A day comes from its month: the month is cached / calculated as
        // one unit, so a single day load also warms the whole month.
        return getMonth(date.year, date.monthValue)
            .firstOrNull { it.date == date }
            ?: settings.settings.first().let { s ->
                PrayerCalculator.computeDay(date, s.latitude, s.longitude, s.method, s.school)
            }
    }

    suspend fun getMonth(year: Int, month: Int): List<PrayerDay> {
        val s = settings.settings.first()
        val file = cacheFile(year, month, s.latitude, s.longitude, s.method, s.school)
        readMonthCache(file)?.let { days ->
            days.forEach { cache[it.date] = it }
            return days
        }
        val online = withTimeoutOrNull(25_000) {
            runCatching {
                api.getMonthCalendar(
                    year = year,
                    month = month,
                    latitude = s.latitude,
                    longitude = s.longitude,
                    method = s.method,
                    school = s.school,
                ).data.map { it.toPrayerDay() }
            }.getOrNull()
        }?.takeIf { it.isNotEmpty() }
        if (online != null) {
            writeMonthCache(file, online)
            online.forEach { cache[it.date] = it }
            return online
        }
        val calculated = PrayerCalculator.computeMonth(
            year, month, s.latitude, s.longitude, s.method, s.school,
        )
        calculated.forEach { cache[it.date] = it }
        return calculated
    }

    /**
     * Download (and cache) every month of [year] in the background.
     * Best effort: months that fail stay on the calculator, which is
     * instant and offline. Cheap after the first run — cached months
     * are returned from disk without a network call.
     */
    suspend fun prefetchYear(year: Int) {
        for (month in 1..12) {
            runCatching { getMonth(year, month) }
        }
    }

    fun observeDay(date: LocalDate): Flow<PrayerDay> = flow { emit(getDay(date)) }

    /** Forbidden windows for a given day, in minutes from midnight. */
    fun forbiddenWindows(day: PrayerDay): List<ForbiddenWindow> {
        fun mins(hhmm: String): Int {
            val (h, m) = hhmm.split(":").map { it.toInt() }
            return h * 60 + m
        }
        return listOf(
            ForbiddenWindow("sunrise", mins(day.sunrise), mins(day.sunrise) + 20),
            ForbiddenWindow("zenith", mins(day.dhuhr) - 5, mins(day.dhuhr)),
            ForbiddenWindow("sunset", mins(day.maghrib) - 20, mins(day.maghrib)),
        )
    }

    /** True when [nowMinutes] (minutes from midnight) falls in a forbidden window. */
    fun isForbiddenNow(day: PrayerDay, nowMinutes: Int): ForbiddenWindow? =
        forbiddenWindows(day).firstOrNull { nowMinutes in it.startMinutes..it.endMinutes }
}
