package io.pixelrox.noor.ui.prayer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.TRACKED_PRAYERS
import io.pixelrox.noor.data.model.DayPrayerStatus
import io.pixelrox.noor.data.model.Prayer
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.home.prayerNameRes
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class TrackerViewModel : ViewModel() {
    private val _yearMonth = MutableStateFlow(YearMonth.now())
    val yearMonth: StateFlow<YearMonth> = _yearMonth
    private val _streak = MutableStateFlow(0)
    val streak: StateFlow<Int> = _streak
    private val _monthPercent = MutableStateFlow(0f)
    val monthPercent: StateFlow<Float> = _monthPercent

    init {
        refreshStats()
    }

    fun prevMonth() {
        _yearMonth.value = _yearMonth.value.minusMonths(1)
        refreshStats()
    }

    fun nextMonth() {
        val next = _yearMonth.value.plusMonths(1)
        if (!next.isAfter(YearMonth.now())) {
            _yearMonth.value = next
            refreshStats()
        }
    }

    fun refreshStats() {
        viewModelScope.launch {
            val ym = _yearMonth.value
            _streak.value = runCatching { NoorDeps.trackerRepository.currentStreak() }.getOrDefault(0)
            _monthPercent.value = runCatching {
                NoorDeps.trackerRepository.monthlyPercentage(ym.year, ym.monthValue)
            }.getOrDefault(0f)
        }
    }

    /** Cycle one prayer: missed (0) -> prayed (1) -> made up (2) -> missed. */
    fun cyclePrayer(date: LocalDate, prayer: Prayer, current: Int) {
        val next = when (current) {
            0 -> 1
            1 -> 2
            else -> 0
        }
        viewModelScope.launch {
            NoorDeps.trackerRepository.setPrayer(date, prayer, next)
            refreshStats()
        }
    }
}

/**
 * Prayer tracker: mark each of the 5 prayers per day as prayed / missed /
 * made up (qada). Shows the streak (consecutive full days), a 7-day bar
 * graph and the monthly percentage.
 */
@Composable
fun PrayerTrackerScreen(navController: NavController) {
    val viewModel: TrackerViewModel = viewModel()
    val yearMonth by viewModel.yearMonth.collectAsState()
    val streak by viewModel.streak.collectAsState()
    val monthPercent by viewModel.monthPercent.collectAsState()
    val monthStatuses by NoorDeps.trackerRepository
        .observeMonth(yearMonth.year, yearMonth.monthValue)
        .collectAsState(initial = emptyList())
    // Owed qaza, live from the same store the ledger reads — so the
    // tracker always shows the same number as the ledger.
    val qazaOwed by NoorDeps.trackerRepository.observeQaza()
        .collectAsState(initial = emptyMap())

    val today = LocalDate.now()
    val isCurrentMonth = yearMonth == YearMonth.now()
    val daysToShow = monthStatuses.filter { !it.date.isAfter(today) }.reversed()
    val last7 = monthStatuses
        .filter { !it.date.isAfter(today) && !it.date.isBefore(today.minusDays(6)) }
        .sortedBy { it.date }

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.tracker_title), navController)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            // Month navigation.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = { viewModel.prevMonth() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
                Text(
                    text = yearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) +
                        " " + yearMonth.year,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(
                    onClick = { viewModel.nextMonth() },
                    enabled = !isCurrentMonth,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }

            // Streak + monthly percentage.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.tracker_streak),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = streak.toString(),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (streak > 0) {
                                stringResource(R.string.tracker_streak_days, streak)
                            } else {
                                stringResource(R.string.tracker_streak_empty)
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Card(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.tracker_month_percent),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = stringResource(
                                R.string.tracker_month_percent_value,
                                monthPercent.toInt(),
                            ),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (monthPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 7-day bar graph (prayers done out of 5 per day).
            if (last7.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.tracker_last_7_days),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    for (status in last7) {
                        val done = doneCount(status)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "$done/5",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height((16 + done * 14).dp)
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(
                                        if (done == 5) MaterialTheme.colorScheme.primary
                                        else if (done == 0) MaterialTheme.colorScheme.surfaceVariant
                                        else MaterialTheme.colorScheme.secondary,
                                    ),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = status.date.dayOfWeek
                                    .getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Text(
                                text = status.date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Legend + hint.
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LegendDot(stringResource(R.string.tracker_legend_prayed), MaterialTheme.colorScheme.primary)
                LegendDot(stringResource(R.string.tracker_legend_missed), MaterialTheme.colorScheme.error)
                LegendDot(stringResource(R.string.tracker_legend_qada), MaterialTheme.colorScheme.secondary)
            }
            Text(
                text = stringResource(R.string.tracker_tap_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            TextButton(
                onClick = { navController.navigate(Routes.QAZA) },
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Text(
                    stringResource(R.string.tracker_qaza_link) +
                        if (qazaOwed.values.sum() > 0) {
                            " • " + stringResource(
                                R.string.qaza_total_owed_value,
                                qazaOwed.values.sum(),
                            )
                        } else {
                            ""
                        },
                )
            }

            // Day rows (today first).
            if (daysToShow.isEmpty()) {
                Text(
                    text = stringResource(R.string.tracker_no_data),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            for (status in daysToShow) {
                DayRow(
                    status = status,
                    isToday = status.date == today,
                    onCycle = { prayer ->
                        viewModel.cyclePrayer(status.date, prayer, statusValue(status, prayer))
                    },
                )
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun DayRow(
    status: DayPrayerStatus,
    isToday: Boolean,
    onCycle: (Prayer) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isToday) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isToday) {
                        stringResource(R.string.tracker_today)
                    } else {
                        status.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${status.date.dayOfMonth} ${status.date.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${doneCount(status)}/5",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                for (prayer in TRACKED_PRAYERS) {
                    PrayerChip(
                        prayer = prayer,
                        status = statusValue(status, prayer),
                        onClick = { onCycle(prayer) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PrayerChip(prayer: Prayer, status: Int, onClick: () -> Unit) {
    val (label, container, content) = when (status) {
        1 -> Triple(
            stringResource(prayerNameRes(prayer)),
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.onPrimary,
        )
        2 -> Triple(
            stringResource(prayerNameRes(prayer)),
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.onSecondary,
        )
        else -> Triple(
            stringResource(prayerNameRes(prayer)),
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = when (status) {
                    1 -> Icons.Filled.Check
                    2 -> Icons.Filled.History
                    else -> Icons.Filled.Close
                },
                contentDescription = label,
                tint = content,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}

private fun statusValue(status: DayPrayerStatus, prayer: Prayer): Int = when (prayer) {
    Prayer.FAJR -> status.fajr
    Prayer.DHUHR -> status.dhuhr
    Prayer.ASR -> status.asr
    Prayer.MAGHRIB -> status.maghrib
    Prayer.ISHA -> status.isha
    Prayer.SUNRISE -> 0
}

private fun doneCount(status: DayPrayerStatus): Int =
    listOf(status.fajr, status.dhuhr, status.asr, status.maghrib, status.isha)
        .count { it == 1 || it == 2 }
