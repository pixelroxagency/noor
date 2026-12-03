package io.pixelrox.noor.ui.others

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.PrayerDay
import io.pixelrox.noor.ui.components.ErrorState
import io.pixelrox.noor.ui.components.LoadingState
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.SectionTitle
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.ramadanDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "noor_ramadan",
)

/** Per-day fasting tracker, saved in DataStore "noor_ramadan". */
private class RamadanRepository(context: Context) {
    private val dataStore = context.ramadanDataStore

    val fastedDates: Flow<Set<String>> = dataStore.data.map { it[Keys.FASTED].orEmpty() }
    val missedDates: Flow<Set<String>> = dataStore.data.map { it[Keys.MISSED].orEmpty() }

    suspend fun mark(date: LocalDate, fasted: Boolean?) {
        val key = date.toString()
        dataStore.edit { prefs ->
            prefs[Keys.FASTED] = (prefs[Keys.FASTED].orEmpty() - key).let {
                if (fasted == true) it + key else it
            }.toSet()
            prefs[Keys.MISSED] = (prefs[Keys.MISSED].orEmpty() - key).let {
                if (fasted == false) it + key else it
            }.toSet()
        }
    }

    private object Keys {
        val FASTED = stringSetPreferencesKey("fasted_dates")
        val MISSED = stringSetPreferencesKey("missed_dates")
    }
}

/**
 * Ramadan mode: Sehri = Fajr, Iftar = Maghrib, with a live countdown to
 * the next one and a per-day fasting tracker. Outside Ramadan the
 * countdown is labelled approximate (the Hijri month check is by name).
 */
@Composable
fun RamadanScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember { RamadanRepository(context) }
    val scope = rememberCoroutineScope()
    var today by remember { mutableStateOf<PrayerDay?>(null) }
    var monthDays by remember { mutableStateOf<List<PrayerDay>?>(null) }
    var error by remember { mutableStateOf(false) }
    var reloadToken by remember { mutableStateOf(0) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val fasted by repo.fastedDates.collectAsState(initial = emptySet())
    val missed by repo.missedDates.collectAsState(initial = emptySet())

    LaunchedEffect(reloadToken) {
        error = false
        runCatching {
            val nowDate = LocalDate.now()
            today = NoorDeps.prayerRepository.getDay(nowDate)
            monthDays = NoorDeps.prayerRepository.getMonth(nowDate.year, nowDate.monthValue)
        }.onFailure { error = true }
    }
    // Tick the countdown every minute.
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            now = LocalDateTime.now()
        }
    }

    val isRamadan = today?.hijriMonthEn?.equals("Ramadan", ignoreCase = true) == true

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.ramadan_title), navController)
        when {
            error -> ErrorState(stringResource(R.string.error_network)) { reloadToken++ }
            today == null -> LoadingState(stringResource(R.string.loading))
            else -> {
                val day = today!!
                val sehri = parseTime(day.date, day.fajr)
                val iftar = parseTime(day.date, day.maghrib)
                val (nextLabel, nextTime) = if (now.isBefore(sehri)) {
                    stringResource(R.string.ramadan_next_sehri) to sehri
                } else if (now.isBefore(iftar)) {
                    stringResource(R.string.ramadan_next_iftar) to iftar
                } else {
                    stringResource(R.string.ramadan_next_sehri) to sehri.plusDays(1)
                }
                val remaining = java.time.Duration.between(now, nextTime)
                val totalSeconds = remaining.seconds.coerceAtLeast(0)
                val countdown = "%02d:%02d:%02d".format(
                    totalSeconds / 3600,
                    (totalSeconds % 3600) / 60,
                    totalSeconds % 60,
                )

                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item {
                        if (!isRamadan) {
                            Text(
                                stringResource(R.string.ramadan_not_ramadan),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(nextLabel.format(countdown), style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    "${stringResource(R.string.ramadan_sehri)}: ${day.fajr}    ${stringResource(R.string.ramadan_iftar)}: ${day.maghrib}",
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                        }
                    }
                    item { SectionTitle(stringResource(R.string.ramadan_tracker_title)) }
                    item {
                        Text(
                            stringResource(R.string.ramadan_tracker_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    item {
                        val fastedThisMonth = monthDays.orEmpty().count { fasted.contains(it.date.toString()) }
                        Text(
                            stringResource(R.string.ramadan_fasted_count, fastedThisMonth),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    items(monthDays.orEmpty()) { d ->
                        val key = d.date.toString()
                        val status = when {
                            fasted.contains(key) -> true
                            missed.contains(key) -> false
                            else -> null
                        }
                        // One card per day with two real toggle chips (on/off
                        // like the prayer tracker). The old two plain text
                        // buttons looked like labels, not controls, and Boss
                        // reported there was no on/off option at all.
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column {
                                    Text(
                                        d.date.format(DateTimeFormatter.ofPattern("dd MMM yyyy")),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        "${d.hijriDay} ${d.hijriMonthEn} ${d.hijriYear}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = status == true,
                                        onClick = {
                                            scope.launch {
                                                repo.mark(d.date, if (status == true) null else true)
                                            }
                                        },
                                        label = { Text(stringResource(R.string.ramadan_fasted)) },
                                        leadingIcon = if (status == true) {
                                            {
                                                Icon(
                                                    Icons.Filled.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        } else null,
                                    )
                                    FilterChip(
                                        selected = status == false,
                                        onClick = {
                                            scope.launch {
                                                repo.mark(d.date, if (status == false) null else false)
                                            }
                                        },
                                        label = { Text(stringResource(R.string.ramadan_missed)) },
                                        leadingIcon = if (status == false) {
                                            {
                                                Icon(
                                                    Icons.Filled.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        } else null,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseTime(date: LocalDate, hhmm: String): LocalDateTime {
    val (h, m) = hhmm.split(":").map { it.toInt() }
    return date.atTime(h, m)
}
