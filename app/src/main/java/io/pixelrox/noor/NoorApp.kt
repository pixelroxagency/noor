package io.pixelrox.noor

import android.app.Application
import io.pixelrox.noor.data.NoorDeps
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Application class. Holds the [NoorDeps] singleton graph (Retrofit services,
 * repositories, DataStore) so feature ViewModels can access shared
 * dependencies without a DI framework.
 */
class NoorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NoorDeps.init(this)
        // Warm the offline timetable: download the whole current year
        // (12 months) in the background so the monthly timetable and the
        // Hijri calendar open instantly afterwards, with no internet.
        // Months that fail to download stay on the on-device calculator,
        // which is instant and offline from the first launch.
        CoroutineScope(Dispatchers.IO).launch {
            val today = LocalDate.now()
            runCatching { NoorDeps.prayerRepository.prefetchYear(today.year) }
            if (today.monthValue == 12) {
                runCatching { NoorDeps.prayerRepository.prefetchYear(today.year + 1) }
            }
        }
    }
}
