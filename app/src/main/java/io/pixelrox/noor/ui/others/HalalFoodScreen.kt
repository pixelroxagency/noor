package io.pixelrox.noor.ui.others

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.MosqueRepository
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.HalalPlace
import io.pixelrox.noor.ui.components.ErrorState
import io.pixelrox.noor.ui.components.LoadingState
import io.pixelrox.noor.ui.components.NoorTopBar

/**
 * Halal food shop finder — same Overpass / OpenStreetMap source as the
 * mosques screen. The web lookup was once slow/erroring, so a failure
 * shows a retry button instead of a dead screen.
 */
@Composable
fun HalalFoodScreen(navController: NavController) {
    val context = LocalContext.current
    val settings by NoorDeps.settingsRepository.settings
        .collectAsState(initial = NoorDeps.settingsRepository.defaultSettings)
    val repo = remember {
        MosqueRepository(NoorDeps.overpass, NoorDeps.overpassMirror, context.filesDir)
    }
    var places by remember { mutableStateOf<List<HalalPlace>?>(null) }
    var showingCached by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var reloadToken by remember { mutableStateOf(0) }

    LaunchedEffect(settings.latitude, settings.longitude, reloadToken) {
        error = false
        showingCached = false
        places = runCatching {
            repo.nearbyHalalFood(settings.latitude, settings.longitude)
        }.onSuccess { showingCached = repo.lastResultWasCached }
            .onFailure { error = true }.getOrNull()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.halal_title), navController)
        Text(
            stringResource(R.string.halal_source_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (showingCached && places != null) {
            Text(
                stringResource(R.string.nearby_cached_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        when {
            error -> ErrorState(stringResource(R.string.error_network)) { reloadToken++ }
            places == null -> LoadingState(stringResource(R.string.loading))
            places!!.isEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(stringResource(R.string.halal_empty), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { reloadToken++ }, modifier = Modifier.padding(top = 16.dp)) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(places!!) { place ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable {
                                val uri = Uri.parse(
                                    "geo:${place.latitude},${place.longitude}?q=${Uri.encode(place.name)}",
                                )
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Filled.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(place.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${place.kind.replaceFirstChar { it.uppercase() }} · ${formatDistance(place.distanceMeters)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(stringResource(R.string.mosques_directions), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
