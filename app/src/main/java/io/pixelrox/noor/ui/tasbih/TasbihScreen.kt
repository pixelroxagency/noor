package io.pixelrox.noor.ui.tasbih

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.TasbihRepository
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.SectionTitle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tasbih (Zikir): a big tap counter per dhikr, today's total, and reset.
 * Each tap gives haptic feedback and a quick press animation on the counter.
 * Counts persist per day in the "noor_tasbih" DataStore and roll over at
 * midnight (see TasbihRepository).
 */
@Composable
fun TasbihScreen(navController: NavController) {
    val repository = NoorDeps.tasbihRepository
    val counts by repository.counts().collectAsState(
        initial = TasbihRepository.DHIKRS.associate { it.id to 0 },
    )
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var selectedId by remember { mutableStateOf(TasbihRepository.DHIKRS.first().id) }
    var pressScale by remember { mutableFloatStateOf(1f) }
    val animatedScale by animateFloatAsState(targetValue = pressScale, label = "tasbih-press")

    val selected = TasbihRepository.DHIKRS.first { it.id == selectedId }
    val count = counts[selectedId] ?: 0
    val todayTotal = counts.values.sum()
    val targetReached = count >= TasbihRepository.DEFAULT_TARGET

    Scaffold(
        topBar = { NoorTopBar(stringResource(R.string.tasbih_title), navController) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            stringResource(R.string.tasbih_today_total),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            todayTotal.toString(),
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            item {
                // Dhikr selector.
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(TasbihRepository.DHIKRS) { dhikr ->
                        FilterChip(
                            selected = dhikr.id == selectedId,
                            onClick = { selectedId = dhikr.id },
                            label = { Text(dhikr.transliteration) },
                        )
                    }
                }
            }
            item {
                Text(
                    selected.arabic,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
                Text(
                    selected.transliteration,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                // Big tap counter.
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            pressScale = 0.92f
                            delay(90)
                            pressScale = 1f
                        }
                        scope.launch { repository.increment(selectedId) }
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .size(220.dp)
                        .scale(animatedScale),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            count.toString(),
                            style = MaterialTheme.typography.displayLarge,
                        )
                        Text(
                            stringResource(R.string.tasbih_tap_to_count),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            item {
                if (targetReached) {
                    Text(
                        stringResource(R.string.tasbih_target_reached),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Text(
                        stringResource(R.string.tasbih_target, TasbihRepository.DEFAULT_TARGET),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { scope.launch { repository.reset(selectedId) } }) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Text(
                            stringResource(R.string.tasbih_reset),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
            item {
                SectionTitle(stringResource(R.string.tasbih_all_counts))
            }
            items(TasbihRepository.DHIKRS) { dhikr ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(dhikr.transliteration, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        (counts[dhikr.id] ?: 0).toString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
