package io.pixelrox.noor.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.pixelrox.noor.MainActivity
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.Prayer
import io.pixelrox.noor.data.model.PrayerDay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Glance home-screen widget: next prayer name + live countdown (as of the
 * last update), plus today's Fajr and Maghrib times. Tapping opens the app.
 *
 * Updates: [DailyRefreshWorker] refreshes it daily, and [AzanScheduler]
 * re-schedules (and the worker updates) after prayer-time changes. Glance
 * widgets cannot tick every second, so the countdown is the remaining time
 * at the last update (at most ~30 min stale via updatePeriodMillis, and
 * refreshed daily / on alarm reschedule).
 *
 * Placement fix: the provider info now supplies initialLayout/previewLayout
 * (res/layout/widget_initial.xml) — without them several launchers could
 * not place the widget at all. provideGlance also no longer blocks
 * indefinitely on the network: the fetch is capped at 10 s, and if it
 * fails the widget still renders (fallback with the saved city) instead of
 * staying blank.
 */
class NoorWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = LocalDate.now()
        val city = runCatching { NoorDeps.settingsRepository.settings.first().city }
            .getOrNull().orEmpty()
        // Cap the network fetch: Glance gives the widget only a short time
        // to render, and a slow/offline fetch used to leave it blank.
        val day = withTimeoutOrNull(10_000) {
            runCatching { NoorDeps.prayerRepository.getDay(today) }.getOrNull()
        }
        val tomorrow = if (day != null) {
            withTimeoutOrNull(10_000) {
                runCatching { NoorDeps.prayerRepository.getDay(today.plusDays(1)) }.getOrNull()
            }
        } else {
            null
        }
        provideContent {
            if (day == null) {
                WidgetFallback(city)
            } else {
                WidgetContent(day, tomorrow, city)
            }
        }
    }

    @Composable
    private fun WidgetFallback(city: String) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0xFF0B3D3A)))
                .padding(16.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Noor",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFC9A227)),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = if (city.isNotBlank()) city else "Prayer times unavailable",
                style = TextStyle(color = ColorProvider(Color.White), fontSize = 16.sp),
            )
            Text(
                text = "Tap to open",
                style = TextStyle(color = ColorProvider(Color(0xFFC9A227)), fontSize = 13.sp),
            )
        }
    }

    @Composable
    private fun WidgetContent(day: PrayerDay, tomorrow: PrayerDay?, city: String) {
        val now = LocalDateTime.now()
        val next = nextPrayer(day, tomorrow, now)
        val (nextName, countdown) = if (next != null) {
            val minutes = java.time.Duration.between(now, next.second).toMinutes()
            val hours = minutes / 60
            val mins = minutes % 60
            val name = when (next.first) {
                Prayer.FAJR -> "Fajr"
                Prayer.DHUHR -> "Dhuhr"
                Prayer.ASR -> "Asr"
                Prayer.MAGHRIB -> "Maghrib"
                Prayer.ISHA -> "Isha"
                Prayer.SUNRISE -> "Sunrise"
            } + if (next.third) " (tomorrow)" else ""
            name to if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
        } else {
            "Fajr" to "—"
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0xFF0B3D3A)))
                .padding(16.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Text(
                text = if (city.isNotBlank()) "Noor · $city" else "Noor",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFC9A227)),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = "Next: $nextName",
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = "in $countdown",
                style = TextStyle(color = ColorProvider(Color(0xFFC9A227)), fontSize = 16.sp),
            )
            Spacer(modifier = GlanceModifier.height(8.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Horizontal.Start,
            ) {
                Text(
                    text = "Fajr ${format12h(day.fajr)}",
                    style = TextStyle(color = ColorProvider(Color.White), fontSize = 13.sp),
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = "Maghrib ${format12h(day.maghrib)}",
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = 13.sp,
                        textAlign = TextAlign.End,
                    ),
                )
            }
        }
    }

    private fun nextPrayer(
        day: PrayerDay,
        tomorrow: PrayerDay?,
        now: LocalDateTime,
    ): Triple<Prayer, LocalDateTime, Boolean>? {
        val today = listOf(
            Prayer.FAJR to day.fajr,
            Prayer.DHUHR to day.dhuhr,
            Prayer.ASR to day.asr,
            Prayer.MAGHRIB to day.maghrib,
            Prayer.ISHA to day.isha,
        )
        for ((prayer, hhmm) in today) {
            val time = LocalDateTime.of(day.date, parse(hhmm))
            if (time.isAfter(now)) return Triple(prayer, time, false)
        }
        if (tomorrow != null) {
            return Triple(
                Prayer.FAJR,
                LocalDateTime.of(tomorrow.date, parse(tomorrow.fajr)),
                true,
            )
        }
        return null
    }

    private fun parse(hhmm: String): LocalTime {
        val parts = hhmm.split(":")
        return LocalTime.of(parts[0].toInt(), parts[1].toInt())
    }

    private fun format12h(hhmm: String): String {
        val t = parse(hhmm)
        val hour12 = when (t.hour % 12) {
            0 -> 12
            else -> t.hour % 12
        }
        val amPm = if (t.hour < 12) "AM" else "PM"
        return "$hour12:${t.minute.toString().padStart(2, '0')} $amPm"
    }

    /** Refresh every placed instance of this widget. */
    suspend fun updateAll(context: Context) {
        GlanceAppWidgetManager(context)
            .getGlanceIds(NoorWidget::class.java)
            .forEach { update(context, it) }
    }
}
