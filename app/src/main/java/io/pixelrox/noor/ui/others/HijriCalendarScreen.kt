package io.pixelrox.noor.ui.others

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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

/**
 * Hijri calendar month view. Hijri day numbers, month name and year come
 * from the Aladhan month data (the same source as the prayer timetable),
 * laid out on the Gregorian weekday grid.
 */
@Composable
fun HijriCalendarScreen(navController: NavController) {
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
        NoorTopBar(stringResource(R.string.hijri_title), navController)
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
                text = days?.firstOrNull()?.let {
                    stringResource(R.string.hijri_year_format, it.hijriMonthEn, it.hijriYear)
                } ?: "",
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton(onClick = { month = month.plusMonths(1) }) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
        when {
            error -> ErrorState(stringResource(R.string.error_network)) { reloadToken++ }
            days == null -> LoadingState(stringResource(R.string.loading))
            days!!.isEmpty() -> ErrorState(stringResource(R.string.hijri_no_data)) { reloadToken++ }
            else -> {
                val first = days!!.first()
                val today = LocalDate.now()
                // Weekday header (Sun..Sat) then blank cells before the 1st.
                val blanks = first.date.dayOfWeek.value % 7 // Sunday = 0
                val cells: List<PrayerDay?> = List(blanks) { null } + days!!
                LazyVerticalGrid(
                    columns = GridCells.Fixed(7),
                    contentPadding = PaddingValues(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")) { label ->
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    items(cells) { day ->
                        if (day == null) {
                            Box(modifier = Modifier.aspectRatio(1f))
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .background(
                                        if (day.date == today) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = MaterialTheme.shapes.small,
                                    ),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        day.hijriDay.toString(),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (day.date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        day.date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    text = days!!.groupBy { it.hijriMonthEn }.keys.joinToString(" / "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}
