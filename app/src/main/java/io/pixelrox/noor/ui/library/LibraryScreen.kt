package io.pixelrox.noor.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.SectionTitle
import kotlinx.coroutines.flow.first

private data class LibraryItem(
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector,
    val route: String,
)

/**
 * Islamic Library hub: Quran, Hadith, Dua & Adhkar, Tasbih, plus the
 * continue-reading card (last-read surah/ayah from settings), a bookmarks
 * shortcut, the khatm progress bar (114 surahs = 1 khatm) and the
 * offline-downloads link.
 */
@Composable
fun LibraryScreen(navController: NavController) {
    val settings by remember { mutableStateOf(NoorDeps.settingsRepository) }
    var lastSurah by remember { mutableStateOf(1) }
    var lastAyah by remember { mutableStateOf(1) }
    var khatmDone by remember { mutableStateOf(0) }
    var khatmLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val s = settings.settings.first()
        lastSurah = s.lastReadSurah
        lastAyah = s.lastReadAyah
        // QuranRepository.khatmProgress() returns Flow<Set<Int>> of the
        // surahs marked read; 114 surahs = 1 khatm.
        khatmDone = runCatching {
            NoorDeps.quranRepository.khatmProgress().first().size.coerceIn(0, 114)
        }.getOrDefault(0)
        khatmLoaded = true
    }

    val items = listOf(
        LibraryItem(R.string.library_quran, R.string.library_quran_desc, Icons.Filled.MenuBook, Routes.QURAN),
        LibraryItem(R.string.library_hadith, R.string.library_hadith_desc, Icons.Filled.Book, Routes.HADITH),
        LibraryItem(R.string.library_dua, R.string.library_dua_desc, Icons.Filled.Favorite, Routes.DUA),
        LibraryItem(R.string.library_tasbih, R.string.library_tasbih_desc, Icons.Filled.Loop, Routes.TASBIH),
    )

    Column(modifier = Modifier.fillMaxSize()) {
        SectionTitle(stringResource(R.string.library_title))
        Text(
            text = stringResource(R.string.library_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        // Continue reading card.
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clickable { navController.navigate(Routes.surah(lastSurah)) },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(28.dp))
                Column {
                    Text(stringResource(R.string.library_continue), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.library_continue_desc, lastSurah, lastAyah),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        // Khatm progress bar (114 surahs = 1 khatm).
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clickable { navController.navigate(Routes.KHATM) },
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.library_khatm), style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (khatmDone >= 114) stringResource(R.string.library_khatm_complete)
                        else stringResource(R.string.library_khatm_progress, khatmDone),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (khatmLoaded) {
                    LinearProgressIndicator(
                        progress = khatmDone / 114f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { navController.navigate(item.route) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(item.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Text(stringResource(item.titleRes), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(item.descRes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { navController.navigate(Routes.BOOKMARKS) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Text(stringResource(R.string.library_bookmarks), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.library_bookmarks_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { navController.navigate(Routes.DOWNLOADS) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Text(stringResource(R.string.library_downloads), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.library_downloads_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
