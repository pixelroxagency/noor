package io.pixelrox.noor.ui.quran

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.Ayah
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.SectionTitle
import io.pixelrox.noor.ui.theme.QuranArabicStyle
import kotlinx.coroutines.launch

/**
 * Bookmarked ayahs (tap to open the surah at that ayah) plus the ayah
 * notes list. Ayah text is loaded per surah on demand; the repository's
 * in-memory surah cache keeps repeat visits cheap.
 */
@Composable
fun BookmarksScreen(navController: NavController) {
    val repository = NoorDeps.quranRepository
    val scope = rememberCoroutineScope()
    val bookmarks by repository.bookmarkedAyahs().collectAsState(initial = emptySet())
    val notes by repository.notes().collectAsState(initial = emptyMap())

    // Cache of loaded ayahs per surah: surah -> (ayah number -> Ayah).
    var ayahCache by remember { mutableStateOf<Map<Int, Map<Int, Ayah>>>(emptyMap()) }

    val neededSurahs = remember(bookmarks, notes) {
        (bookmarks.map { it.first } + notes.keys.map { it.first }).toSet()
    }
    LaunchedEffect(neededSurahs) {
        val missing = neededSurahs.filter { it !in ayahCache }
        missing.forEach { surah ->
            runCatching { repository.getSurah(surah) }
                .onSuccess { list ->
                    ayahCache = ayahCache + (surah to list.associateBy { it.number })
                }
        }
    }

    Scaffold(topBar = { NoorTopBar(stringResource(R.string.quran_bookmarks_title), navController) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            item {
                SectionTitle(stringResource(R.string.quran_bookmarks))
            }
            if (bookmarks.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.quran_bookmarks_empty),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                items(bookmarks.sorted(), key = { "${it.first}:${it.second}" }) { (surah, ayahNumber) ->
                    val ayah = ayahCache[surah]?.get(ayahNumber)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clickable { navController.navigate(Routes.surah(surah)) },
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Bookmark, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Surah $surah · ${stringResource(R.string.quran_ayah_number, ayahNumber)}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Spacer(Modifier.weight(1f))
                                IconButton(
                                    onClick = {
                                        scope.launch { repository.toggleBookmark(surah, ayahNumber) }
                                    },
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                            if (ayah != null) {
                                Text(
                                    ayah.arabic,
                                    style = QuranArabicStyle,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                )
                                if (ayah.bengali.isNotBlank()) {
                                    Text(
                                        ayah.bengali,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionTitle(stringResource(R.string.quran_notes_title))
            }
            if (notes.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.quran_notes_empty),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                items(
                    notes.entries.sortedWith(compareBy({ it.key.first }, { it.key.second })),
                    key = { "${it.key.first}:${it.key.second}" },
                ) { (key, note) ->
                    val (surah, ayahNumber) = key
                    val ayah = ayahCache[surah]?.get(ayahNumber)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clickable { navController.navigate(Routes.surah(surah)) },
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Surah $surah · ${stringResource(R.string.quran_ayah_number, ayahNumber)}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Spacer(Modifier.weight(1f))
                                IconButton(
                                    onClick = {
                                        scope.launch { repository.deleteNote(surah, ayahNumber) }
                                    },
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                            if (ayah != null && ayah.arabic.isNotBlank()) {
                                Text(
                                    ayah.arabic,
                                    style = QuranArabicStyle,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                )
                            }
                            Text(
                                note,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
