package io.pixelrox.noor.ui.others

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.PrayerDay
import io.pixelrox.noor.ui.components.ErrorState
import io.pixelrox.noor.ui.components.LoadingState
import io.pixelrox.noor.ui.components.NoorTopBar
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Monthly timetable: Fajr / Sunrise / Dhuhr / Asr / Maghrib / Isha per day. */
@Composable
fun TimetableScreen(navController: NavController) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var days by remember { mutableStateOf<List<PrayerDay>?>(null) }
    var error by remember { mutableStateOf(false) }
    var reloadToken by remember { mutableStateOf(0) }

    LaunchedEffect(month, reloadToken) {
        error = false
        days = runCatching {
            NoorDeps.prayerRepository.getMonth(month.year, month.monthValue)
        }.onFailure { error = true }.getOrNull()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.timetable_title), navController)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = { month = month.minusMonths(1) }) {
                Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = null)
            }
            Text(
                "${month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${month.year}",
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton(onClick = { month = month.plusMonths(1) }) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
        when {
            error -> ErrorState(stringResource(R.string.error_network)) { reloadToken++ }
            days == null -> LoadingState(stringResource(R.string.loading))
            days!!.isEmpty() -> ErrorState(stringResource(R.string.timetable_no_data)) { reloadToken++ }
            else -> {
                val today = LocalDate.now()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(8.dp),
                ) {
                    TimetableRow(
                        listOf(
                            stringResource(R.string.timetable_day),
                            stringResource(R.string.prayer_fajr),
                            stringResource(R.string.prayer_sunrise),
                            stringResource(R.string.prayer_dhuhr),
                            stringResource(R.string.prayer_asr),
                            stringResource(R.string.prayer_maghrib),
                            stringResource(R.string.prayer_isha),
                        ),
                        header = true,
                    )
                    days!!.forEach { day ->
                        TimetableRow(
                            listOf(
                                day.date.dayOfMonth.toString(),
                                day.fajr, day.sunrise, day.dhuhr, day.asr, day.maghrib, day.isha,
                            ),
                            header = false,
                            highlight = day.date == today,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetableRow(cells: List<String>, header: Boolean, highlight: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    header -> MaterialTheme.colorScheme.primaryContainer
                    highlight -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.surface
                },
            )
            .padding(vertical = 8.dp),
    ) {
        cells.forEach { cell ->
            Text(
                cell,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
