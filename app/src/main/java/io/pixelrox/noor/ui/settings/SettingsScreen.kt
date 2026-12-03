package io.pixelrox.noor.ui.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.MediaPlayer
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import io.pixelrox.noor.BuildConfig
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.APP_LANGUAGES
import io.pixelrox.noor.notifications.AzanScheduler
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.SectionTitle
import io.pixelrox.noor.ui.theme.NoorPalettes
import io.pixelrox.noor.widget.NoorWidget
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full Settings screen.
 *
 * (a) Language — all 14 languages with flag + native name + country.
 * (b) Appearance — theme, 5 palette swatches, font size with live preview.
 * (c) Prayer — city, calculation method (method 1 labelled
 *     "Islamic Foundation Bangladesh"), madhab with a description that
 *     changes with the selection and states that ONLY Asr changes.
 * (d) Location — GPS switch (runtime permission + LocationManager).
 * (e) Notifications & azan — lead time, on/off, voice 1..6 with preview,
 *     Fajr smart alarm. (f) Reading — numerals. (g) AI — Gemini API key.
 * (h) About — version + sources.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(navController: NavController) {
    val repo = NoorDeps.settingsRepository
    val settings by repo.settings.collectAsState(initial = repo.defaultSettings)
    val languageName = APP_LANGUAGES.firstOrNull { it.code == settings.language }?.nativeName
        ?: settings.language
    val themeName = stringResource(
        when (settings.themeMode) {
            "dark" -> R.string.settings_theme_dark
            "auto" -> R.string.settings_theme_auto
            else -> R.string.settings_theme_light
        },
    )

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { SectionTitle(stringResource(R.string.settings_title)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column {
                    SettingsMenuRow(
                        icon = Icons.Filled.Language,
                        title = stringResource(R.string.settings_language),
                        summary = languageName,
                        onClick = { navController.navigate(Routes.SETTINGS_LANGUAGE) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.DarkMode,
                        title = stringResource(R.string.settings_appearance),
                        summary = themeName,
                        onClick = { navController.navigate(Routes.SETTINGS_APPEARANCE) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.Schedule,
                        title = stringResource(R.string.settings_prayer),
                        summary = settings.city,
                        onClick = { navController.navigate(Routes.SETTINGS_PRAYER) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.Place,
                        title = stringResource(R.string.settings_location),
                        summary = settings.city,
                        onClick = { navController.navigate(Routes.LOCATION) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.Notifications,
                        title = stringResource(R.string.settings_notifications),
                        summary = stringResource(
                            R.string.settings_notify_minutes_format,
                            settings.notifyMinutes,
                        ),
                        onClick = { navController.navigate(Routes.SETTINGS_NOTIFICATIONS) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.MenuBook,
                        title = stringResource(R.string.settings_reading),
                        summary = stringResource(
                            if (settings.numerals == "bengali") R.string.settings_numerals_bengali
                            else R.string.settings_numerals_latin,
                        ),
                        onClick = { navController.navigate(Routes.SETTINGS_READING) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.ChatBubble,
                        title = stringResource(R.string.settings_ai),
                        summary = if (settings.geminiApiKey.isBlank()) {
                            stringResource(R.string.settings_gemini_key_hint)
                        } else {
                            "••••••••"
                        },
                        onClick = { navController.navigate(Routes.SETTINGS_AI) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.Info,
                        title = stringResource(R.string.settings_about),
                        summary = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                        onClick = { navController.navigate(Routes.SETTINGS_ABOUT) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Shared settings state + update for the sub-screens below. */
@Composable
private fun useSettings(): Pair<io.pixelrox.noor.data.AppSettings, ((io.pixelrox.noor.data.AppSettings) -> io.pixelrox.noor.data.AppSettings) -> Unit> {
    val scope = rememberCoroutineScope()
    val repo = NoorDeps.settingsRepository
    val settings by repo.settings.collectAsState(initial = repo.defaultSettings)
    return settings to { transform -> scope.launch { repo.update(transform) } }
}

/**
 * Language — one dropdown, not 14 rows. The field shows the current
 * language (flag + native name); tapping opens the list and the choice
 * applies immediately.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageSettingsScreen(navController: NavController) {
    val (settings, update) = useSettings()
    var expanded by remember { mutableStateOf(false) }
    val current = APP_LANGUAGES.firstOrNull { it.code == settings.language } ?: APP_LANGUAGES.first()

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.settings_language), navController)
        Text(
            stringResource(R.string.settings_language_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            OutlinedTextField(
                value = "${current.flag}  ${current.nativeName}",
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
                APP_LANGUAGES.forEach { lang ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text("${lang.flag}  ${lang.nativeName}", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    lang.country + if (lang.rtl) " · " + stringResource(R.string.settings_rtl_note) else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = { update { it.copy(language = lang.code) }; expanded = false },
                    )
                }
            }
        }
    }
}

/** Appearance — theme (Light / Dark / System), palette, font size, preview. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettingsScreen(navController: NavController) {
    val (settings, update) = useSettings()

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { NoorTopBar(stringResource(R.string.settings_appearance), navController) }
        item {
            Text(
                stringResource(R.string.settings_theme),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        item {
            // FlowRow, not Row: "স্বয়ংক্রিয় (সিস্টেম)" is wide, and in
            // other languages (e.g. French) the three chips do not fit on
            // one line — a Row squeezes/clips the last one.
            FlowRow(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "light" to R.string.settings_theme_light,
                    "dark" to R.string.settings_theme_dark,
                    "auto" to R.string.settings_theme_auto,
                ).forEach { (id, label) ->
                    ChoiceChip(
                        label = stringResource(label),
                        selected = settings.themeMode == id,
                        onClick = { update { it.copy(themeMode = id) } },
                    )
                }
            }
        }
        item {
            Text(
                stringResource(R.string.settings_palette),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        item {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                NoorPalettes.forEach { palette ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { update { it.copy(paletteId = palette.id) } },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(palette.primaryLight)
                                .border(
                                    width = if (settings.paletteId == palette.id) 3.dp else 1.dp,
                                    color = if (settings.paletteId == palette.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                ),
                        )
                        Text(
                            stringResource(
                                when (palette.id) {
                                    "midnight" -> R.string.settings_palette_midnight
                                    "royal" -> R.string.settings_palette_royal
                                    "forest" -> R.string.settings_palette_forest
                                    "maroon" -> R.string.settings_palette_maroon
                                    else -> R.string.settings_palette_teal
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        item {
            Text(
                stringResource(R.string.settings_font_size),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        item {
            Row(modifier = Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "s" to R.string.settings_font_small,
                    "m" to R.string.settings_font_medium,
                    "l" to R.string.settings_font_large,
                    "xl" to R.string.settings_font_xl,
                ).forEach { (id, label) ->
                    ChoiceChip(
                        label = stringResource(label),
                        selected = settings.fontSizeId == id,
                        onClick = { update { it.copy(fontSizeId = id) } },
                    )
                }
            }
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_preview), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.settings_preview_arabic), style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
    }
}

/** Prayer — city, calculation method, madhab (only Asr changes). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrayerSettingsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = NoorDeps.settingsRepository
    val (settings, update) = useSettings()

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { NoorTopBar(stringResource(R.string.settings_prayer), navController) }
        item {
            var cityText by remember(settings.city) { mutableStateOf(settings.city) }
            var cityNotFound by remember { mutableStateOf(false) }
            // Saving only the name never moved the prayer times (video
            // 2026-12-03: Boss typed "Dhaka" here and times stayed put).
            // Save now looks the place up with Geocoder and saves its real
            // coordinates, turns GPS follow-me OFF (a manual city and GPS
            // would fight each other), and re-schedules the alarms and
            // refreshes the widget. If the place is not found, the old
            // times are left untouched and a message shows.
            OutlinedTextField(
                value = cityText,
                onValueChange = { cityText = it; cityNotFound = false },
                label = { Text(stringResource(R.string.settings_city)) },
                placeholder = { Text(stringResource(R.string.settings_city_hint)) },
                singleLine = true,
                isError = cityNotFound,
                supportingText = if (cityNotFound) {
                    { Text(stringResource(R.string.location_not_found)) }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                trailingIcon = {
                    TextButton(onClick = {
                        val name = cityText.trim()
                        if (name.isEmpty()) return@TextButton
                        scope.launch {
                            val place = withContext(Dispatchers.IO) {
                                runCatching {
                                    Geocoder(context, Locale.getDefault())
                                        .getFromLocationName(name, 1)?.firstOrNull()
                                }.getOrNull()
                            }
                            if (place == null) {
                                cityNotFound = true
                                return@launch
                            }
                            repo.update {
                                it.copy(
                                    city = name,
                                    latitude = place.latitude,
                                    longitude = place.longitude,
                                    gpsEnabled = false,
                                )
                            }
                            AzanScheduler.scheduleAllPrayers(context)
                            runCatching { NoorWidget().updateAll(context) }
                        }
                    }) {
                        Text(stringResource(R.string.save))
                    }
                },
            )
        }
        item {
            Text(
                stringResource(R.string.settings_method),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        item { MethodPicker(selected = settings.method, onSelect = { update { it.copy(method = it) } }) }
        item {
            Text(
                stringResource(R.string.settings_madhab),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        item {
            FlowRow(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "hanafi" to R.string.settings_madhab_hanafi,
                    "shafii" to R.string.settings_madhab_shafii,
                    "ahlehadith" to R.string.settings_madhab_ahlehadith,
                ).forEach { (id, label) ->
                    ChoiceChip(
                        label = stringResource(label),
                        selected = settings.madhab == id,
                        onClick = { update { it.copy(madhab = id) } },
                    )
                }
            }
        }
        item {
            Text(
                stringResource(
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
                stringResource(R.string.settings_madhab_updates_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
}

/** Notifications & azan — lead time, on/off, voice 1..6 with preview, Fajr smart alarm. */
@Composable
fun NotificationsSettingsScreen(navController: NavController) {
    val (settings, update) = useSettings()

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { NoorTopBar(stringResource(R.string.settings_notifications), navController) }
        item {
            Text(
                stringResource(R.string.settings_notify_minutes),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Text(
                stringResource(R.string.settings_notify_minutes_format, settings.notifyMinutes),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Slider(
                value = settings.notifyMinutes.toFloat(),
                onValueChange = { update { it.copy(notifyMinutes = it.toInt().coerceIn(0, 30)) } },
                valueRange = 0f..30f,
                steps = 5,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.settings_adhan),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = settings.adhanEnabled,
                    onCheckedChange = { update { it.copy(adhanEnabled = it) } },
                )
            }
        }
        item {
            Text(
                stringResource(R.string.settings_adhan_voice),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        item { AdhanVoicePicker(selected = settings.adhanVoice, onSelect = { update { it.copy(adhanVoice = it) } }) }
        item {
            Text(
                stringResource(R.string.settings_fajr_alarm),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Text(
                if (settings.fajrAlarmMinutes == 0) stringResource(R.string.settings_fajr_alarm_off)
                else stringResource(R.string.settings_fajr_alarm_format, settings.fajrAlarmMinutes),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Slider(
                value = settings.fajrAlarmMinutes.toFloat(),
                onValueChange = { update { it.copy(fajrAlarmMinutes = it.toInt().coerceIn(0, 60)) } },
                valueRange = 0f..60f,
                steps = 11,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

/** Reading — numerals (Bengali / Latin). */
@Composable
fun ReadingSettingsScreen(navController: NavController) {
    val (settings, update) = useSettings()

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.settings_reading), navController)
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(
                label = stringResource(R.string.settings_numerals_bengali),
                selected = settings.numerals == "bengali",
                onClick = { update { it.copy(numerals = "bengali") } },
            )
            ChoiceChip(
                label = stringResource(R.string.settings_numerals_latin),
                selected = settings.numerals == "latin",
                onClick = { update { it.copy(numerals = "latin") } },
            )
        }
    }
}

/** AI assistant — Gemini API key. */
@Composable
fun AiSettingsScreen(navController: NavController) {
    val (settings, update) = useSettings()
    var keyText by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.settings_ai), navController)
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            OutlinedTextField(
                value = keyText,
                onValueChange = { keyText = it },
                label = { Text(stringResource(R.string.settings_gemini_key)) },
                placeholder = { Text(stringResource(R.string.settings_gemini_key_hint)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    TextButton(onClick = { update { it.copy(geminiApiKey = keyText.trim()) } }) {
                        Text(stringResource(R.string.save))
                    }
                },
            )
            Text(
                stringResource(R.string.settings_gemini_key_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** About — version + sources. */
@Composable
fun AboutSettingsScreen(navController: NavController) {
    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.settings_about), navController)
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Text(stringResource(R.string.settings_sources), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Common Aladhan calculation methods; method 1 is the Bangladesh default. */
private val ALADHAN_METHODS = listOf(
    1 to R.string.settings_method_karachi,
    2 to null, 3 to null, 4 to null, 5 to null, 7 to null, 8 to null,
    9 to null, 10 to null, 11 to null, 13 to null, 15 to null, 16 to null,
    17 to null, 20 to null, 21 to null,
)

private fun methodLabel(id: Int): String = when (id) {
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
private fun MethodPicker(selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        OutlinedTextField(
            value = methodLabel(selected),
            onValueChange = {},
            readOnly = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
        )
        // Height-capped: with 16 methods the menu used to run off the
        // bottom of the screen (video 2026-12-03) and its last items could
        // not be reached without scrolling inside an uncapped menu.
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            ALADHAN_METHODS.forEach { (id, _) ->
                DropdownMenuItem(
                    text = { Text(methodLabel(id)) },
                    onClick = { onSelect(id); expanded = false },
                )
            }
        }
    }
}

/**
 * GPS switch: requests ACCESS_FINE_LOCATION at runtime, then listens to
 * LocationManager (GPS provider) directly — no Play Services dependency.
 * On a move of ~500 m the saved latitude/longitude/city are updated
 * ("Current location"), which re-derives prayer times from the new place.
 */
@Composable
private fun GpsRow(enabled: Boolean, onToggle: (Boolean) -> Unit) {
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
                            city = "Current location",
                        )
                    }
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

/**
 * Azan voice 1..6 with a preview button. Preview streams the Aladhan
 * adhan audio for that voice (cdn.aladhan.com/audio/adhans/a1.mp3 … a6.mp3)
 * — verify the exact files play on a real phone.
 *
 * Video 2026-12-03: tapping Preview gave no feedback at all — the button
 * just highlighted, with no sign the voice was playing and no way to stop
 * it. The button now shows which voice is previewing (Pause icon + "Stop"
 * text); tapping it again stops, starting another voice stops the first,
 * and it clears itself when the audio finishes.
 */
@Composable
private fun AdhanVoicePicker(selected: Int, onSelect: (Int) -> Unit) {
    val context = LocalContext.current
    var previewError by remember { mutableStateOf(false) }
    var previewingVoice by remember { mutableStateOf<Int?>(null) }
    val player = remember { MediaPlayer() }
    DisposableEffect(Unit) {
        player.setOnCompletionListener { previewingVoice = null }
        onDispose { player.release() }
    }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        (1..6).forEach { voice ->
            val isPreviewing = previewingVoice == voice
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(voice) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected == voice, onClick = { onSelect(voice) })
                Text(
                    stringResource(R.string.settings_adhan_voice_format, voice),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    if (isPreviewing) {
                        runCatching { player.stop() }
                        previewingVoice = null
                        return@TextButton
                    }
                    previewError = false
                    try {
                        player.reset()
                        player.setDataSource("https://cdn.aladhan.com/audio/adhans/a$voice.mp3")
                        player.setOnPreparedListener { it.start() }
                        player.setOnErrorListener { _, _, _ ->
                            previewError = true; previewingVoice = null; true
                        }
                        player.prepareAsync()
                        previewingVoice = voice
                    } catch (_: Exception) {
                        previewError = true
                        previewingVoice = null
                    }
                }) {
                    Icon(
                        if (isPreviewing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        stringResource(
                            if (isPreviewing) R.string.quran_stop
                            else R.string.settings_adhan_preview,
                        ),
                    )
                }
            }
        }
        if (previewError) {
            Text(
                stringResource(R.string.settings_adhan_preview_error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
