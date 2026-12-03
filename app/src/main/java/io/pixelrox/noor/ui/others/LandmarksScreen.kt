package io.pixelrox.noor.ui.others

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.ui.components.NoorTopBar

/**
 * Islamic landmarks by country. The user picks a country first (dropdown),
 * then sees that country's places. Every place card has a Google Maps
 * button: tapping it opens the place directly in Google Maps (the Maps
 * app when installed, otherwise the browser). No network is needed for
 * the list itself — it is built into the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LandmarksScreen(navController: NavController) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(LANDMARK_COUNTRIES.first()) }
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.landmarks_title), navController)
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            OutlinedTextField(
                value = "${selected.nameBn} (${selected.nameEn})",
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.landmarks_select_country)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.heightIn(max = 320.dp),
            ) {
                LANDMARK_COUNTRIES.forEach { country ->
                    DropdownMenuItem(
                        text = { Text("${country.nameBn} (${country.nameEn})") },
                        onClick = { selected = country; expanded = false },
                    )
                }
            }
        }
        Text(
            stringResource(R.string.landmarks_count, selected.places.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(selected.places) { place ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(place.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            place.city,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(place.descriptionBn, style = MaterialTheme.typography.bodyMedium)
                        Button(
                            onClick = {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(place.mapsUrl())),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Filled.Place, contentDescription = null)
                            Text(stringResource(R.string.landmarks_maps_button))
                        }
                    }
                }
            }
        }
    }
}
