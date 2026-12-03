package io.pixelrox.noor.ui.others

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.SectionTitle

/** Hajj & Umrah guide — static Bengali steps with short English summaries. */
@Composable
fun HajjScreen(navController: NavController) {
    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.hajj_title), navController)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                Text(
                    stringResource(R.string.hajj_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                SectionTitle(stringResource(R.string.hajj_steps_title))
            }
            itemsIndexed(HAJJ_STEPS) { index, step ->
                HajjStepCard(index + 1, step)
            }
            item { SectionTitle(stringResource(R.string.hajj_umrah_title)) }
            itemsIndexed(UMRAH_STEPS) { index, step ->
                HajjStepCard(index + 1, step)
            }
        }
    }
}

@Composable
private fun HajjStepCard(number: Int, step: HajjStep) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "$number. ${step.titleBn} (${step.titleEn})",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(step.descriptionBn, style = MaterialTheme.typography.bodyLarge)
            Text(step.descriptionEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
