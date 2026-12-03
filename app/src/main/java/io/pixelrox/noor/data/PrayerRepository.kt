package io.pixelrox.noor.data

import android.content.Context
import io.pixelrox.noor.data.api.AladhanService
import io.pixelrox.noor.data.api.toPrayerDay
import io.pixelrox.noor.data.model.ForbiddenWindow
import io.pixelrox.noor.data.model.PrayerDay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/**
 * Prayer-times repository (Aladhan). Times are fetched per day / per month
 * and cached in memory; a WorkManager job refreshes the current day.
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
) {
    private val dayFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    private val cache = mutableMapOf<LocalDate, PrayerDay>()

    suspend fun getDay(date: LocalDate): PrayerDay {
        cache[date]?.let { return it }
        val s = settings.settings.first()
        val response = api.getDayTimings(
            date = date.format(dayFormatter),
            latitude = s.latitude,
            longitude = s.longitude,
            method = s.method,
            school = s.school,
        )
        val day = response.data.toPrayerDay()
        cache[date] = day
        return day
    }

    suspend fun getMonth(year: Int, month: Int): List<PrayerDay> {
        val s = settings.settings.first()
        val response = api.getMonthCalendar(
            year = year,
            month = month,
            latitude = s.latitude,
            longitude = s.longitude,
            method = s.method,
            school = s.school,
        )
        val days = response.data.map { it.toPrayerDay() }
        days.forEach { cache[it.date] = it }
        return days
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
