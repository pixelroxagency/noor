package io.pixelrox.noor.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.Prayer
import io.pixelrox.noor.data.model.PrayerDay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Schedules exact alarms for prayer reminders, the adhan and the Fajr
 * smart alarm via [AlarmManager.setExactAndAllowWhileIdle].
 *
 * - Reminder: prayer time minus [settings.notifyMinutes].
 * - Adhan: at the prayer time itself, only when [settings.adhanEnabled].
 * - Fajr smart alarm: Fajr minus [settings.fajrAlarmMinutes], only when > 0.
 *
 * Called after boot ([BootReceiver]), after a settings change (the Settings
 * screen / any settings save should call [scheduleAllPrayers]), and daily by
 * [DailyRefreshWorker], which also fetches the new day's times. Today's
 * remaining prayers plus tomorrow's Fajr are scheduled, so the next Fajr is
 * never missed after Isha.
 *
 * NOTE: [SettingsRepository.settingsValue] never returns (it collects a
 * never-ending DataStore flow), so settings are always read with
 * `settings.first()` here.
 */
object AzanScheduler {

    const val EXTRA_KIND = "kind"
    const val EXTRA_PRAYER_KEY = "prayer_key"
    const val EXTRA_PRAYER_NAME_KEY = "prayer_name_key"
    const val EXTRA_TIME_TEXT = "time_text"

    const val KIND_REMINDER = "reminder"
    const val KIND_AZAN = "azan"
    const val KIND_FAJR_ALARM = "fajr_alarm"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Fire-and-forget entry point for receivers / settings saves. */
    fun scheduleAllPrayers(context: Context) {
        scope.launch { reschedule(context.applicationContext) }
    }

    /** Cancel every Noor alarm, then schedule today's + tomorrow's Fajr. */
    suspend fun reschedule(context: Context) {
        val appContext = context.applicationContext
        cancelAll(appContext)
        val settings = NoorDeps.settingsRepository.settings.first()
        val today = LocalDate.now()
        val now = LocalDateTime.now()
        val todayDay = runCatching { NoorDeps.prayerRepository.getDay(today) }.getOrNull()
            ?: return
        val tomorrowDay = runCatching {
            NoorDeps.prayerRepository.getDay(today.plusDays(1))
        }.getOrNull()

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val canExact = NotificationHelper.canScheduleExactAlarms(appContext)

        fun schedule(trigger: LocalDateTime, kind: String, prayer: Prayer, day: PrayerDay) {
            if (!trigger.isAfter(now)) return
            val timeText = timeOf(day, prayer)
            val intent = Intent(appContext, PrayerAlarmReceiver::class.java).apply {
                action = "io.pixelrox.noor.ALARM_${kind}_${prayer.key}"
                putExtra(EXTRA_KIND, kind)
                putExtra(EXTRA_PRAYER_KEY, prayer.key)
                putExtra(EXTRA_TIME_TEXT, timeText)
            }
            val requestCode = requestCode(kind, prayer)
            val pending = PendingIntent.getBroadcast(
                appContext,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val triggerMillis = trigger.atZone(ZoneId.systemDefault())
                .toInstant().toEpochMilli()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pending,
                )
            } else {
                // Exact-alarm permission off: fall back to an inexact alarm
                // rather than scheduling nothing. The Notifications screen
                // prompts the user to enable exact alarms.
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pending,
                )
            }
        }

        val prayers = listOf(
            Prayer.FAJR to todayDay.fajr,
            Prayer.DHUHR to todayDay.dhuhr,
            Prayer.ASR to todayDay.asr,
            Prayer.MAGHRIB to todayDay.maghrib,
            Prayer.ISHA to todayDay.isha,
        )
        for ((prayer, hhmm) in prayers) {
            val prayerTime = LocalDateTime.of(today, parseTime(hhmm))
            if (settings.notifyMinutes > 0) {
                schedule(prayerTime.minusMinutes(settings.notifyMinutes.toLong()), KIND_REMINDER, prayer, todayDay)
            }
            if (settings.adhanEnabled) {
                schedule(prayerTime, KIND_AZAN, prayer, todayDay)
            }
        }
        if (settings.fajrAlarmMinutes > 0) {
            val fajrToday = LocalDateTime.of(today, parseTime(todayDay.fajr))
            schedule(
                fajrToday.minusMinutes(settings.fajrAlarmMinutes.toLong()),
                KIND_FAJR_ALARM,
                Prayer.FAJR,
                todayDay,
            )
        }
        // Tomorrow's Fajr, so the alarm survives past Isha.
        if (tomorrowDay != null) {
            val tomorrow = today.plusDays(1)
            val fajrTomorrow = LocalDateTime.of(tomorrow, parseTime(tomorrowDay.fajr))
            if (settings.notifyMinutes > 0) {
                schedule(fajrTomorrow.minusMinutes(settings.notifyMinutes.toLong()), KIND_REMINDER, Prayer.FAJR, tomorrowDay)
            }
            if (settings.adhanEnabled) {
                schedule(fajrTomorrow, KIND_AZAN, Prayer.FAJR, tomorrowDay)
            }
            if (settings.fajrAlarmMinutes > 0) {
                schedule(
                    fajrTomorrow.minusMinutes(settings.fajrAlarmMinutes.toLong()),
                    KIND_FAJR_ALARM,
                    Prayer.FAJR,
                    tomorrowDay,
                )
            }
        }

        DailyRefreshWorker.enqueue(appContext)
    }

    /** Cancel all alarms previously scheduled by [reschedule]. */
    fun cancelAll(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (kind in listOf(KIND_REMINDER, KIND_AZAN, KIND_FAJR_ALARM)) {
            for (prayer in Prayer.values()) {
                val intent = Intent(appContext, PrayerAlarmReceiver::class.java).apply {
                    action = "io.pixelrox.noor.ALARM_${kind}_${prayer.key}"
                }
                val pending = PendingIntent.getBroadcast(
                    appContext,
                    requestCode(kind, prayer),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
    }

    private fun requestCode(kind: String, prayer: Prayer): Int {
        val kindCode = when (kind) {
            KIND_REMINDER -> 1
            KIND_AZAN -> 2
            KIND_FAJR_ALARM -> 3
            else -> 0
        }
        return prayer.ordinal * 10 + kindCode
    }

    private fun parseTime(hhmm: String): java.time.LocalTime {
        val parts = hhmm.split(":")
        return java.time.LocalTime.of(parts[0].toInt(), parts[1].toInt())
    }

    private fun timeOf(day: PrayerDay, prayer: Prayer): String = when (prayer) {
        Prayer.FAJR -> day.fajr
        Prayer.SUNRISE -> day.sunrise
        Prayer.DHUHR -> day.dhuhr
        Prayer.ASR -> day.asr
        Prayer.MAGHRIB -> day.maghrib
        Prayer.ISHA -> day.isha
    }
}
