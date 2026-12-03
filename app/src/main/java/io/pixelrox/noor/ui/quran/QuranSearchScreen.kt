package io.pixelrox.noor.ui.quran

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.api.AyahSearchMatch
import io.pixelrox.noor.data.model.SurahInfo
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.PremiumSearchBar
import io.pixelrox.noor.ui.components.SectionTitle
import io.pixelrox.noor.ui.theme.QuranArabicStyle
import kotlinx.coroutines.launch

/**
 * Advanced Quran search.
 *
 * (a) Surah picker: an editable dropdown — typing filters the 114
 * surahs by number, English name, Arabic name or translation — with
 * revelation filter chips (All / Meccan / Medinan) above it.
 * (b) After a surah is picked: an info card plus an ayah-number field
 * (validated against that surah's ayah count) with "Go to ayah" and
 * "Read surah" buttons. Going to an ayah opens the reader scrolled
 * straight to it.
 * (c) Ayah text search: Arabic words via the AlQuran Cloud search
 * endpoint; results show a short snippet plus surah and ayah number,
 * and tapping one opens the reader at that ayah.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranSearchScreen(navController: NavController) {
    val repository = NoorDeps.quranRepository
    val scope = rememberCoroutineScope()
    var surahs by remember { mutableStateOf<List<SurahInfo>?>(null) }
    var listError by remember { mutableStateOf(false) }

    var revelationFilter by remember { mutableStateOf("all") }
    var surahQuery by remember { mutableStateOf("") }
    var surahExpanded by remember { mutableStateOf(false) }
    var selectedSurah by remember { mutableStateOf<SurahInfo?>(null) }
    var ayahText by remember { mutableStateOf("") }
    var ayahInvalid by remember { mutableStateOf(false) }

    var searchKeyword by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searchDone by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf(false) }
    var searchCount by remember { mutableStateOf(0) }
    var searchResults by remember { mutableStateOf<List<AyahSearchMatch>>(emptyList()) }

    fun loadList() {
        scope.launch {
            listError = false
            runCatching { surahs = repository.getSurahList() }
                .onFailure { listError = true }
        }
    }

    LaunchedEffect(Unit) { loadList() }

    val filteredSurahs = remember(surahs, surahQuery, revelationFilter) {
        val q = surahQuery.trim()
        surahs.orEmpty().filter { s ->
            (revelationFilter == "all" ||
                s.revelationType.equals(revelationFilter, ignoreCase = true)) &&
                (q.isEmpty() ||
                    s.number.toString() == q ||
                    s.nameEnglish.contains(q, ignoreCase = true) ||
                    s.nameArabic.contains(q) ||
                    s.nameEnglishTranslation.contains(q, ignoreCase = true))
        }
    }

    fun runTextSearch() {
        val keyword = searchKeyword.trim()
        if (keyword.isEmpty()) return
        searching = true
        searchDone = false
        searchError = false
        scope.launch {
            runCatching { NoorDeps.quran.searchAyahs(keyword) }
                .onSuccess {
                    searchResults = it.data.matches
                    searchCount = it.data.count
                    searchDone = true
                }
                .onFailure {
                    searchResults = emptyList()
                    searchCount = 0
                    searchDone = true
                    searchError = true
                }
            searching = false
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { NoorTopBar(stringResource(R.string.quran_search_advanced), navController) }

        // ---- (a) Surah picker ----
        item { SectionTitle(stringResource(R.string.quran_search_surah)) }
        item {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "all" to R.string.quran_search_revelation_all,
                    "Meccan" to R.string.quran_meccan,
                    "Medinan" to R.string.quran_medinan,
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = revelationFilter == id,
                        onClick = { revelationFilter = id },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
        }
        item {
            ExposedDropdownMenuBox(
                expanded = surahExpanded,
                onExpandedChange = { surahExpanded = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                OutlinedTextField(
                    value = surahQuery,
                    onValueChange = { text ->
                        surahQuery = text
                        surahExpanded = true
                        // The typed text no longer matches the picked surah.
                        val picked = selectedSurah
                        if (picked != null && text != "${picked.number}. ${picked.nameEnglish}") {
                            selectedSurah = null
                            ayahText = ""
                            ayahInvalid = false
                        }
                    },
                    label = { Text(stringResource(R.string.quran_search_surah_hint)) },
                    singleLine = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = surahExpanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                )
                ExposedDropdownMenu(
                    expanded = surahExpanded,
                    onDismissRequest = { surahExpanded = false },
                    modifier = Modifier.heightIn(max = 320.dp),
                ) {
                    if (listError) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.quran_error_load)) },
                            onClick = { surahExpanded = false; loadList() },
                        )
                    } else if (filteredSurahs.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.quran_no_results)) },
                            onClick = { surahExpanded = false },
                            enabled = false,
                        )
                    } else {
                        filteredSurahs.forEach { s ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("${s.number}. ${s.nameEnglish}", style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            s.nameEnglishTranslation,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                onClick = {
                                    selectedSurah = s
                                    surahQuery = "${s.number}. ${s.nameEnglish}"
                                    ayahText = ""
                                    ayahInvalid = false
                                    surahExpanded = false
                                },
                            )
                        }
                    }
                }
            }
        }

        // ---- (b) Picked surah: info + ayah number ----
        val picked = selectedSurah
        if (picked != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(picked.nameEnglish, style = MaterialTheme.typography.titleMedium)
                        Text(picked.nameArabic, style = QuranArabicStyle)
                        Text(
                            stringResource(R.string.quran_ayah_count, picked.ayahCount) + " · " +
                                if (picked.revelationType.equals("Meccan", ignoreCase = true)) {
                                    stringResource(R.string.quran_meccan)
                                } else {
                                    stringResource(R.string.quran_medinan)
                                },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = ayahText,
                    onValueChange = { ayahText = it.filter { ch -> ch.isDigit() }; ayahInvalid = false },
                    label = { Text(stringResource(R.string.quran_search_ayah_number)) },
                    singleLine = true,
                    isError = ayahInvalid,
                    supportingText = if (ayahInvalid) {
                        { Text(stringResource(R.string.quran_search_ayah_invalid, picked.ayahCount)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val ayah = ayahText.toIntOrNull()
                            if (ayah == null || ayah !in 1..picked.ayahCount) {
                                ayahInvalid = true
                            } else {
                                navController.navigate(Routes.surah(picked.number, ayah))
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.quran_search_go_ayah)) }
                    OutlinedButton(
                        onClick = { navController.navigate(Routes.surah(picked.number)) },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.quran_search_read_surah)) }
                }
            }
        }

        // ---- (c) Ayah text search ----
        item { SectionTitle(stringResource(R.string.quran_search_text)) }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PremiumSearchBar(
                    value = searchKeyword,
                    onValueChange = { searchKeyword = it },
                    placeholder = stringResource(R.string.quran_search_text_hint),
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { runTextSearch() }, enabled = !searching) {
                    Text(stringResource(R.string.quran_search_button))
                }
            }
        }
        if (searching) {
            // Plain indicator, not LoadingState/ErrorState: those use
            // fillMaxSize, which is wrong inside a LazyColumn item.
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }
        } else if (searchDone) {
            if (searchError) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            stringResource(R.string.quran_search_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = { runTextSearch() }) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
            } else if (searchResults.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.quran_search_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                item {
                    Text(
                        stringResource(R.string.quran_search_results, searchCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                // Cap the list: a common word can match thousands of ayahs.
                items(searchResults.take(50), key = { it.number }) { match ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clickable {
                                navController.navigate(
                                    Routes.surah(match.surah.number, match.numberInSurah),
                                )
                            },
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                match.text.take(120),
                                style = QuranArabicStyle,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                "${match.surah.englishName} — " +
                                    stringResource(R.string.quran_ayah_number, match.numberInSurah),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
