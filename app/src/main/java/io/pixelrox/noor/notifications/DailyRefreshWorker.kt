package io.pixelrox.noor.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.widget.NoorWidget
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Daily refresh: fetches the new day's prayer times, re-schedules all
 * alarms (including tomorrow's Fajr), settles yesterday's tracker/qaza
 * rollover, and refreshes the home-screen widget. Runs once a day;
 * [enqueue] is idempotent (KEEP) and is called from [AzanScheduler] and
 * after boot.
 */
class DailyRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    companion object {
        const val UNIQUE_WORK_NAME = "noor_daily_refresh"

        fun enqueue(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyRefreshWorker>(24, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    override suspend fun doWork(): Result {
        val context = applicationContext
        return try {
            // Fetch (and cache) today's times — this also warms the cache
            // for the widget and Home screen.
            runCatching { NoorDeps.prayerRepository.getDay(LocalDate.now()) }
            // Settle yesterday's missed prayers into the qaza ledger.
            runCatching { NoorDeps.trackerRepository.settlePastDays() }
            // Re-schedule all alarms with the fresh times.
            AzanScheduler.reschedule(context)
            // Refresh the Glance widget.
            runCatching { NoorWidget().updateAll(context) }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
