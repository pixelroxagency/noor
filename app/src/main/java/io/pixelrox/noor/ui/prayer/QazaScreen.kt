package io.pixelrox.noor.ui.prayer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.TRACKED_PRAYERS
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.SectionTitle
import io.pixelrox.noor.ui.home.prayerNameRes
import kotlinx.coroutines.launch

/**
 * Qaza ledger: prayers missed at the end of a day are added automatically
 * (see [TrackerRepository.settlePastDays]); tapping "Made up one" clears
 * one owed prayer of that kind. Missed prayers from before the app was
 * installed (or untracked days) are added by hand with the "+" button —
 * the tracker itself can only clear what is owed, never add to it.
 */
@Composable
fun QazaScreen(navController: NavController) {
    val qaza by NoorDeps.trackerRepository.observeQaza()
        .collectAsState(initial = emptyMap())
    val scope = rememberCoroutineScope()
    val totalOwed = qaza.values.sum()

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.qaza_title), navController)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (totalOwed == 0) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.qaza_total_owed),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = if (totalOwed == 0) {
                            stringResource(R.string.qaza_none_owed)
                        } else {
                            stringResource(R.string.qaza_total_owed_value, totalOwed)
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (totalOwed == 0) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.qaza_total_owed_value, 0),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            for (prayer in TRACKED_PRAYERS) {
                val owed = qaza[prayer] ?: 0
                Spacer(Modifier.height(8.dp))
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(prayerNameRes(prayer)),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.qaza_owed_count, owed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        // Add one owed prayer by hand (missed before the
                        // app was installed, or on an untracked day).
                        // Every prayer is shown, not just the ones with
                        // something owed, so there is always a place to add.
                        OutlinedButton(onClick = {
                            scope.launch {
                                NoorDeps.trackerRepository.addQaza(prayer)
                            }
                        }) {
                            Text(stringResource(R.string.qaza_add_one))
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    NoorDeps.trackerRepository.markQadaMadeUp(prayer)
                                }
                            },
                            enabled = owed > 0,
                        ) {
                            Text(stringResource(R.string.qaza_made_up))
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            SectionTitle(stringResource(R.string.qaza_how_title))
            Text(
                text = stringResource(R.string.qaza_how_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(12.dp))
            TextButton(
                onClick = { navController.navigate(Routes.TRACKER) },
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Text(stringResource(R.string.qaza_open_tracker))
            }
        }
    }
}
