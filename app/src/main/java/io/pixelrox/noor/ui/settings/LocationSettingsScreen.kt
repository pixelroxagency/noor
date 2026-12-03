package io.pixelrox.noor.ui.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.notifications.AzanScheduler
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.SectionTitle
import io.pixelrox.noor.widget.NoorWidget
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated Location screen — this is what the city / location row on Home
 * opens. It shows ONLY location-related settings (city, GPS, calculation
 * method, madhab), never the full Settings screen.
 *
 * Two real bugs fixed here (they also explain why "change city" felt broken):
 * 1. Typing a city name used to save only the display name — the latitude /
 *    longitude behind the prayer times never changed. Saving now looks the
 *    place up with Geocoder and saves its coordinates too.
 * 2. Changing location never re-scheduled alarms or refreshed the widget.
 *    Every save here now re-schedules prayer alarms and refreshes the
 *    home-screen widget, so Home, the timetable and the widget update together.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationSettingsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = NoorDeps.settingsRepository
    val settings by repo.settings.collectAsState(initial = repo.defaultSettings)

    var cityText by remember(settings.city) { mutableStateOf(settings.city) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isDetecting by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }

    fun update(transform: (io.pixelrox.noor.data.AppSettings) -> io.pixelrox.noor.data.AppSettings) {
        scope.launch { repo.update(transform) }
    }

    /** Re-derive times, alarms and widget after any location/method change. */
    fun refreshTimes() {
        AzanScheduler.scheduleAllPrayers(context)
        scope.launch { runCatching { NoorWidget().updateAll(context) } }
    }

    fun applyDetectedLocation(location: Location, placeName: String?) {
        scope.launch {
            repo.update {
                it.copy(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    city = placeName ?: context.getString(R.string.settings_gps_current),
                    gpsEnabled = true,
                )
            }
            refreshTimes()
            statusMessage = context.getString(R.string.location_saved)
            isDetecting = false
        }
    }

    /** One-shot "use my current location": last-known fix first, then one GPS fix. */
    fun detectNow() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionDenied = true
            return
        }
        isDetecting = true
        statusMessage = null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        scope.launch {
            val known = manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (known != null) {
                val name = withContext(Dispatchers.IO) { placeName(context, known) }
                applyDetectedLocation(known, name)
                return@launch
            }
            // No last-known fix: ask for one fresh fix, then stop listening.
            lateinit var listener: LocationListener
            listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    scope.launch {
                        runCatching { manager.removeUpdates(listener) }
                        val name = withContext(Dispatchers.IO) { placeName(context, location) }
                        applyDetectedLocation(location, name)
                    }
                }
                override fun onProviderDisabled(provider: String) {
                    isDetecting = false
                    statusMessage = context.getString(R.string.location_detect_failed)
                }
            }
            try {
                manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER, 0L, 0f, listener,
                )
            } catch (_: SecurityException) {
                isDetecting = false
                permissionDenied = true
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionDenied = !granted
        if (granted) detectNow() else isDetecting = false
    }

    Scaffold(topBar = { NoorTopBar(stringResource(R.string.location_title), navController) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            // Current location.
            SectionTitle(stringResource(R.string.location_current_title))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            text = settings.city,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(
                                R.string.location_coordinates,
                                settings.latitude,
                                settings.longitude,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (settings.gpsEnabled) {
                            Text(
                                text = stringResource(R.string.home_gps_active),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }

            // Detect my location now.
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        detectNow()
                    } else {
                        permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                },
                enabled = !isDetecting,
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(
                        if (isDetecting) R.string.location_detecting
                        else R.string.location_detect,
                    ),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (permissionDenied) {
                Text(
                    text = stringResource(R.string.settings_gps_permission),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            // City — saving looks up real coordinates, not just the name.
            SectionTitle(stringResource(R.string.settings_city))
            OutlinedTextField(
                value = cityText,
                onValueChange = { cityText = it; statusMessage = null },
                label = { Text(stringResource(R.string.settings_city)) },
                placeholder = { Text(stringResource(R.string.settings_city_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                trailingIcon = {
                    TextButton(onClick = {
                        val name = cityText.trim()
                        if (name.isEmpty()) return@TextButton
                        scope.launch {
                            val found = withContext(Dispatchers.IO) {
                                runCatching { lookupPlace(context, name) }.getOrNull()
                            }
                            if (found != null) {
                                repo.update {
                                    it.copy(
                                        city = found.first,
                                        latitude = found.second,
                                        longitude = found.third,
                                        gpsEnabled = false,
                                    )
                                }
                                refreshTimes()
                                statusMessage = context.getString(R.string.location_saved)
                            } else {
                                // Keep the old coordinates: saving a name the
                                // device cannot find must not silently move
                                // the prayer times to the wrong place.
                                statusMessage = context.getString(R.string.location_not_found)
                            }
                        }
                    }) {
                        Text(stringResource(R.string.save))
                    }
                },
            )
            Text(
                text = stringResource(R.string.location_city_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            statusMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            // GPS follow-me switch (same behaviour as in Settings).
            SectionTitle(stringResource(R.string.settings_location))
            LocationGpsRow(
                enabled = settings.gpsEnabled,
                onToggle = { enabled ->
                    update { it.copy(gpsEnabled = enabled) }
                    if (!enabled) refreshTimes()
                },
            )

            // Calculation method + madhab — these belong to the location
            // because they change the times for this place.
            SectionTitle(stringResource(R.string.settings_prayer))
            Text(
                stringResource(R.string.settings_method),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LocationMethodPicker(
                selected = settings.method,
                onSelect = {
                    update { current -> current.copy(method = it) }
                    refreshTimes()
                },
            )
            Text(
                stringResource(R.string.settings_madhab),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "hanafi" to R.string.settings_madhab_hanafi,
                    "shafii" to R.string.settings_madhab_shafii,
                    "ahlehadith" to R.string.settings_madhab_ahlehadith,
                ).forEach { (id, label) ->
                    LocationChoiceChip(
                        label = stringResource(label),
                        selected = settings.madhab == id,
                        onClick = {
                            update { it.copy(madhab = id) }
                            refreshTimes()
                        },
                    )
                }
            }
            Text(
                text = stringResource(
                    when (settings.madhab) {
                        "shafii" -> R.string.settings_madhab_shafii_desc
                        "ahlehadith" -> R.string.settings_madhab_ahlehadith_desc
                        else -> R.string.settings_madhab_hanafi_desc
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Text(
                text = stringResource(R.string.location_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = { navController.navigate(Routes.SETTINGS) },
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Text(stringResource(R.string.location_open_settings))
            }
        }
    }
}

@Composable
private fun LocationChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private val LOCATION_METHODS = listOf(1, 2, 3, 4, 5, 7, 8, 9, 10, 11, 13, 15, 16, 17, 20, 21)

private fun locationMethodLabel(id: Int): String = when (id) {
    1 -> "Islamic Foundation Bangladesh (Karachi)"
    2 -> "ISNA (North America)"
    3 -> "Muslim World League"
    4 -> "Umm al-Qura University, Makkah"
    5 -> "Egyptian General Authority of Survey"
    7 -> "University of Tehran"
    8 -> "Gulf Region"
    9 -> "Kuwait"
    10 -> "Qatar"
    11 -> "Singapore"
    13 -> "Diyanet (Turkey)"
    15 -> "Moonsighting Committee"
    16 -> "Dubai"
    17 -> "Malaysia"
    20 -> "Indonesia"
    21 -> "Morocco"
    else -> "Method $id"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocationMethodPicker(selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        OutlinedTextField(
            value = locationMethodLabel(selected),
            onValueChange = {},
            readOnly = true,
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
            LOCATION_METHODS.forEach { id ->
                DropdownMenuItem(
                    text = { Text(locationMethodLabel(id)) },
                    onClick = { onSelect(id); expanded = false },
                )
            }
        }
    }
}

/** GPS switch: requests permission, then follows LocationManager (GPS provider). */
@Composable
private fun LocationGpsRow(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var permissionDenied by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionDenied = !granted
        if (granted) onToggle(true)
    }
    val locationManager = remember {
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val listener = LocationListener { location: Location ->
            val repo = NoorDeps.settingsRepository
            scope.launch {
                val current = repo.settings.first()
                val moved = FloatArray(1)
                Location.distanceBetween(
                    current.latitude, current.longitude,
                    location.latitude, location.longitude, moved,
                )
                if (moved[0] >= 500f) {
                    repo.update {
                        it.copy(
                            latitude = location.latitude,
                            longitude = location.longitude,
                            city = context.getString(R.string.settings_gps_current),
                        )
                    }
                    AzanScheduler.scheduleAllPrayers(context)
                    runCatching { NoorWidget().updateAll(context) }
                }
            }
        }
        try {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER, 30_000L, 500f, listener,
                )
            }
        } catch (_: SecurityException) {
            permissionDenied = true
        }
        onDispose { locationManager.removeUpdates(listener) }
    }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_gps), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.settings_gps_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = { want ->
                    if (want) {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            onToggle(true)
                        } else {
                            launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        }
                    } else {
                        onToggle(false)
                    }
                },
            )
        }
        if (permissionDenied) {
            Text(
                stringResource(R.string.settings_gps_permission),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** "City, Country" for a place name, with coordinates. Null when not found. */
@Suppress("DEPRECATION")
private fun lookupPlace(context: Context, query: String): Triple<String, Double, Double>? {
    val geocoder = Geocoder(context, Locale.getDefault())
    val results = geocoder.getFromLocationName(query, 1).orEmpty()
    val first = results.firstOrNull() ?: return null
    val name = listOfNotNull(first.locality, first.adminArea, first.countryName)
        .distinct().joinToString(", ").ifBlank { query }
    return Triple(name, first.latitude, first.longitude)
}

/** Locality / city name for a GPS fix, or null. */
@Suppress("DEPRECATION")
private fun placeName(context: Context, location: Location): String? {
    val geocoder = Geocoder(context, Locale.getDefault())
    val results = runCatching {
        geocoder.getFromLocation(location.latitude, location.longitude, 1)
    }.getOrNull().orEmpty()
    val first = results.firstOrNull() ?: return null
    return listOfNotNull(first.locality, first.subAdminArea, first.adminArea, first.countryName)
        .distinct().joinToString(", ").ifBlank { null }
}
