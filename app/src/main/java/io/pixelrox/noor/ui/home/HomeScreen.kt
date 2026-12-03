package io.pixelrox.noor.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.Dua
import io.pixelrox.noor.data.model.ForbiddenWindow
import io.pixelrox.noor.data.model.Prayer
import io.pixelrox.noor.data.model.PrayerDay
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.ErrorState
import io.pixelrox.noor.ui.components.LoadingState
import io.pixelrox.noor.ui.components.SectionTitle
import io.pixelrox.noor.ui.theme.NoorGold
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// ---- Shared prayer-time helpers (also used by NotificationsScreen) --------

private val BENGALI_DIGITS = listOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

fun convertDigits(text: String, numerals: String): String {
    if (numerals != "bengali") return text
    return text.map { if (it.isDigit()) BENGALI_DIGITS[it.digitToInt()] else it }.joinToString("")
}

/** "HH:mm" -> minutes from midnight. */
fun parseMinutes(hhmm: String): Int {
    val parts = hhmm.split(":")
    return parts[0].toInt() * 60 + parts[1].toInt()
}

fun parseLocalTime(hhmm: String): LocalTime {
    val parts = hhmm.split(":")
    return LocalTime.of(parts[0].toInt(), parts[1].toInt())
}

/** "HH:mm" -> 12-hour text, e.g. "5:12 AM" (Bengali digits when requested). */
fun formatPrayerTime(hhmm: String, numerals: String): String {
    val t = parseLocalTime(hhmm)
    val hour12 = when (t.hour % 12) {
        0 -> 12
        else -> t.hour % 12
    }
    val amPm = if (t.hour < 12) "AM" else "PM"
    return convertDigits("$hour12:${t.minute.toString().padStart(2, '0')} $amPm", numerals)
}

/** Minutes from midnight -> 12-hour text. */
fun formatMinutes(minutes: Int, numerals: String): String {
    val h = (minutes / 60) % 24
    val m = minutes % 60
    val hour12 = when (h % 12) {
        0 -> 12
        else -> h % 12
    }
    val amPm = if (h < 12) "AM" else "PM"
    return convertDigits("$hour12:${m.toString().padStart(2, '0')} $amPm", numerals)
}

fun hijriDateLine(day: PrayerDay): String =
    "${day.hijriDay} ${day.hijriMonthEn} ${day.hijriYear} AH · ${day.hijriWeekdayEn}"

/** Aladhan spells it "Ramaḍān" — match loosely. */
fun isRamadan(day: PrayerDay): Boolean =
    day.hijriMonthEn.contains("rama", ignoreCase = true)

fun prayerNameRes(prayer: Prayer): Int = when (prayer) {
    Prayer.FAJR -> R.string.prayer_fajr
    Prayer.SUNRISE -> R.string.prayer_sunrise
    Prayer.DHUHR -> R.string.prayer_dhuhr
    Prayer.ASR -> R.string.prayer_asr
    Prayer.MAGHRIB -> R.string.prayer_maghrib
    Prayer.ISHA -> R.string.prayer_isha
}

fun timeOf(day: PrayerDay, prayer: Prayer): String = when (prayer) {
    Prayer.FAJR -> day.fajr
    Prayer.SUNRISE -> day.sunrise
    Prayer.DHUHR -> day.dhuhr
    Prayer.ASR -> day.asr
    Prayer.MAGHRIB -> day.maghrib
    Prayer.ISHA -> day.isha
}

data class NextPrayer(val prayer: Prayer, val dateTime: LocalDateTime, val isTomorrow: Boolean)

/** Next of the five prayers (Sunrise is not a prayer). Falls back to tomorrow's Fajr. */
fun nextPrayerInfo(day: PrayerDay, tomorrow: PrayerDay?, now: LocalDateTime): NextPrayer? {
    for (prayer in listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)) {
        val time = LocalDateTime.of(day.date, parseLocalTime(timeOf(day, prayer)))
        if (time.isAfter(now)) return NextPrayer(prayer, time, false)
    }
    if (tomorrow != null) {
        return NextPrayer(
            Prayer.FAJR,
            LocalDateTime.of(tomorrow.date, parseLocalTime(tomorrow.fajr)),
            true,
        )
    }
    return null
}

/** Duration -> "HH:MM:SS" (hours may exceed 24 for tomorrow's Fajr). */
fun countdownHms(duration: Duration, numerals: String): String {
    val totalSeconds = duration.seconds.coerceAtLeast(0)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return convertDigits(
        "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}",
        numerals,
    )
}

fun forbiddenLabelRes(window: ForbiddenWindow): Int = when (window.labelKey) {
    "sunrise" -> R.string.forbidden_sunrise
    "zenith" -> R.string.forbidden_zenith
    "sunset" -> R.string.forbidden_sunset
    else -> R.string.forbidden_sunrise
}

// ---- ViewModel -------------------------------------------------------------

class HomeViewModel : ViewModel() {
    private val _day = MutableStateFlow<PrayerDay?>(null)
    val day: StateFlow<PrayerDay?> = _day
    private val _tomorrow = MutableStateFlow<PrayerDay?>(null)
    val tomorrow: StateFlow<PrayerDay?> = _tomorrow
    private val _dua = MutableStateFlow<Dua?>(null)
    val dua: StateFlow<Dua?> = _dua
    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            try {
                val today = LocalDate.now()
                _day.value = NoorDeps.prayerRepository.getDay(today)
                _tomorrow.value = runCatching {
                    NoorDeps.prayerRepository.getDay(today.plusDays(1))
                }.getOrNull()
                _dua.value = runCatching {
                    NoorDeps.duaRepository.duaOfTheDay(today)
                }.getOrNull()
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _loading.value = false
            }
        }
    }
}

// ---- Screen ----------------------------------------------------------------

/**
 * Home — mirrors the web app, with NO menu shortcut grid. The footer
 * (Home / Islamic Library / Others / Settings) is the navigation.
 */
@Composable
fun HomeScreen(navController: NavController) {
    val viewModel: HomeViewModel = viewModel()
    val settings by NoorDeps.settingsRepository.settings.collectAsState(
        initial = NoorDeps.settingsRepository.defaultSettings,
    )
    val day by viewModel.day.collectAsState()
    val tomorrow by viewModel.tomorrow.collectAsState()
    val dua by viewModel.dua.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()

    // Reload times when the location / method / school changes.
    LaunchedEffect(settings.latitude, settings.longitude, settings.method, settings.school) {
        viewModel.load()
    }

    // Tick every second for the countdown ring.
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = LocalDateTime.now()
        }
    }

    val todayStatus by produceState(initialValue = null, key1 = LocalDate.now()) {
        value = runCatching { NoorDeps.trackerRepository.getStatus(LocalDate.now()) }.getOrNull()
    }

    val scope = rememberCoroutineScope()
    val isDark = when (settings.themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    if (loading && day == null) {
        LoadingState(stringResource(R.string.home_loading_times))
        return
    }
    if (error != null && day == null) {
        ErrorState(stringResource(R.string.error_network)) { viewModel.load() }
        return
    }
    val prayerDay = day ?: return

    val next = nextPrayerInfo(prayerDay, tomorrow, now)
    val nowMinutes = now.hour * 60 + now.minute
    val activeForbidden = NoorDeps.prayerRepository.isForbiddenNow(prayerDay, nowMinutes)
    val reminderDue = next != null &&
        Duration.between(now, next.dateTime).toMinutes() <= settings.notifyMinutes &&
        Duration.between(now, next.dateTime).toMinutes() >= 0
    val showBadge = reminderDue || activeForbidden != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp),
    ) {
        // Header: greeting + city, bell (with badge), theme toggle.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_greeting),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable {
                        navController.navigate(Routes.SETTINGS)
                    },
                ) {
                    Icon(
                        Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = settings.city,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (settings.gpsEnabled) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.home_gps_active),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
            BadgedBox(
                badge = {
                    if (showBadge) {
                        Badge(containerColor = MaterialTheme.colorScheme.error)
                    }
                },
            ) {
                IconButton(onClick = { navController.navigate(Routes.NOTIFICATIONS) }) {
                    Icon(
                        Icons.Filled.Notifications,
                        contentDescription = stringResource(R.string.home_notifications_button),
                    )
                }
            }
            IconButton(onClick = {
                scope.launch {
                    NoorDeps.settingsRepository.update {
                        it.copy(themeMode = if (isDark) "light" else "dark")
                    }
                }
            }) {
                Icon(
                    if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                    contentDescription = stringResource(R.string.home_theme_button),
                )
            }
        }

        // Hijri date line.
        Text(
            text = hijriDateLine(prayerDay),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        // Ramadan banner (only during Ramadan, approximate Hijri date).
        if (isRamadan(prayerDay)) {
            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable { navController.navigate(Routes.RAMADAN) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_ramadan_banner),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { navController.navigate(Routes.RAMADAN) }) {
                        Text(stringResource(R.string.home_ramadan_open))
                    }
                }
            }
        }

        // Next-prayer countdown hero with large gold progress ring.
        if (next != null) {
            val remaining = Duration.between(now, next.dateTime)
            val prevTime = previousPrayerTime(prayerDay, now) ?: now.toLocalDate().atStartOfDay()
            val total = Duration.between(prevTime, next.dateTime).seconds.coerceAtLeast(1)
            val progress = 1f - (remaining.seconds.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            Spacer(Modifier.height(16.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.home_next_prayer),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.size(180.dp),
                            color = NoorGold,
                            trackColor = MaterialTheme.colorScheme.surface,
                            strokeWidth = 10.dp,
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(prayerNameRes(next.prayer)) +
                                    if (next.isTomorrow) " (${stringResource(R.string.home_next_fajr_tomorrow)})" else "",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = formatPrayerTime(timeOf(prayerDay, next.prayer), settings.numerals),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = countdownHms(remaining, settings.numerals),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = NoorGold,
                            )
                        }
                    }
                }
            }
        } else {
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.home_prayer_passed),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        // Reminder banner (due within notifyMinutes).
        if (reminderDue && next != null) {
            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            R.string.home_reminder_banner,
                            stringResource(prayerNameRes(next.prayer)),
                            Duration.between(now, next.dateTime).toMinutes().toInt(),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        // Prayed-today summary + links to tracker / qaza / widget.
        todayStatus?.let { status ->
            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_prayed_today),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.home_of_five, status.prayedCount),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    TextButton(onClick = { navController.navigate(Routes.TRACKER) }) {
                        Text(stringResource(R.string.home_tracker_open))
                    }
                }
                Row(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                    TextButton(onClick = { navController.navigate(Routes.QAZA) }) {
                        Text(stringResource(R.string.home_qaza_open))
                    }
                    TextButton(onClick = { navController.navigate(Routes.WIDGET) }) {
                        Text(stringResource(R.string.home_widget_open))
                    }
                }
            }
        }

        // Today's prayer list.
        Spacer(Modifier.height(8.dp))
        SectionTitle(stringResource(R.string.home_today))
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Column {
                for (prayer in listOf(
                    Prayer.FAJR, Prayer.SUNRISE, Prayer.DHUHR,
                    Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA,
                )) {
                    val isNext = next != null && next.prayer == prayer && !next.isTomorrow
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isNext) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface,
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(prayerNameRes(prayer)),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = formatPrayerTime(timeOf(prayerDay, prayer), settings.numerals),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }

        // Forbidden times.
        Spacer(Modifier.height(8.dp))
        SectionTitle(stringResource(R.string.home_forbidden_title))
        if (activeForbidden != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            R.string.home_forbidden_active_warning,
                            stringResource(forbiddenLabelRes(activeForbidden)),
                            formatMinutes(activeForbidden.endMinutes, settings.numerals),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                for (window in NoorDeps.prayerRepository.forbiddenWindows(prayerDay)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(forbiddenLabelRes(window)),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                            color = if (window == activeForbidden) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(
                                R.string.home_forbidden_window,
                                formatMinutes(window.startMinutes, settings.numerals),
                                formatMinutes(window.endMinutes, settings.numerals),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.home_forbidden_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        // Dua of the Day.
        dua?.let { d ->
            Spacer(Modifier.height(8.dp))
            SectionTitle(stringResource(R.string.home_dua_of_day))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = d.title(settings.language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (d.arabic.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = d.arabic,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { navController.navigate(Routes.DUA) }) {
                        Text(stringResource(R.string.home_read_with_meaning))
                    }
                }
            }
        }
    }
}

/** Most recent prayer time at or before now today (for the ring's progress). */
private fun previousPrayerTime(day: PrayerDay, now: LocalDateTime): LocalDateTime? {
    var prev: LocalDateTime? = null
    for (prayer in listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)) {
        val time = LocalDateTime.of(day.date, parseLocalTime(timeOf(day, prayer)))
        if (!time.isAfter(now)) prev = time
    }
    return prev
}
