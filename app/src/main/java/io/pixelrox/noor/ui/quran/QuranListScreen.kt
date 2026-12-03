package io.pixelrox.noor.ui.quran

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import io.pixelrox.noor.data.model.SurahInfo
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.ErrorState
import io.pixelrox.noor.ui.components.LoadingState
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.PremiumSearchBar
import io.pixelrox.noor.ui.components.SectionTitle
import io.pixelrox.noor.ui.theme.QuranArabicStyle
import kotlinx.coroutines.launch

/** Quran hub: all 114 surahs with search, plus a Continue-reading card. */
@Composable
fun QuranListScreen(navController: NavController) {
    val repository = NoorDeps.quranRepository
    val scope = rememberCoroutineScope()
    var surahs by remember { mutableStateOf<List<SurahInfo>?>(null) }
    var error by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var lastRead by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    fun load() {
        scope.launch {
            error = false
            runCatching {
                surahs = repository.getSurahList()
                lastRead = repository.getLastRead()
            }.onFailure { error = true }
        }
    }

    LaunchedEffect(Unit) { load() }

    val filtered = remember(surahs, query) {
        val list = surahs.orEmpty()
        val q = query.trim()
        if (q.isEmpty()) list
        else list.filter { s ->
            s.number.toString() == q ||
                s.nameEnglish.contains(q, ignoreCase = true) ||
                s.nameArabic.contains(q) ||
                s.nameEnglishTranslation.contains(q, ignoreCase = true)
        }
    }

    Scaffold(topBar = { NoorTopBar(stringResource(R.string.quran_title), navController) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            PremiumSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.quran_search_hint),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { navController.navigate(Routes.HIFZ) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.quran_hifz)) }
                OutlinedButton(
                    onClick = { navController.navigate(Routes.BOOKMARKS) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.quran_bookmarks)) }
                OutlinedButton(
                    onClick = { navController.navigate(Routes.KHATM) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.quran_khatm)) }
            }

            OutlinedButton(
                onClick = { navController.navigate(Routes.QURAN_SEARCH) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) { Text(stringResource(R.string.quran_search_advanced)) }

            when {
                error -> ErrorState(stringResource(R.string.quran_error_load), onRetry = ::load)
                surahs == null -> LoadingState()
                else -> {
                    // Continue-reading card (only when not searching).
                    if (query.isBlank()) {
                        lastRead?.let { (surahNumber, ayahNumber) ->
                            val surah = surahs?.firstOrNull { it.number == surahNumber }
                            if (surah != null) {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                        .clickable {
                                            navController.navigate(Routes.surah(surahNumber))
                                        },
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Filled.Bookmark, contentDescription = null)
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                stringResource(R.string.quran_continue_reading),
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                            Text(
                                                "${surah.nameEnglish} — ${stringResource(R.string.quran_surah_of, surahNumber)} · " +
                                                    stringResource(R.string.quran_ayah_number, ayahNumber),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (query.isBlank()) {
                        SectionTitle(stringResource(R.string.quran_title))
                    }
                    if (filtered.isEmpty()) {
                        Text(
                            stringResource(R.string.quran_no_results),
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(filtered, key = { it.number }) { surah ->
                                SurahRow(surah) {
                                    navController.navigate(Routes.surah(surah.number))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahRow(surah: SurahInfo, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Number circle: centred with a Box, not a hand-tuned top padding
        // (the old padding(top = 10.dp) sat the number off-centre).
        Surface(
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = surah.number.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(surah.nameEnglish, style = MaterialTheme.typography.titleMedium)
            Text(
                surah.nameEnglishTranslation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "${if (surah.revelationType.equals("Meccan", ignoreCase = true)) stringResource(R.string.quran_meccan) else stringResource(R.string.quran_medinan)} · " +
                    stringResource(R.string.quran_ayah_count, surah.ayahCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Arabic name: one line only, at a size that fits the column.
        // Before this it used the 24sp/44sp reader style with no width
        // limit, so long names (e.g. سُورَةُ الْكَوْثَرِ) wrapped to two
        // lines and the second line crowded the book icon below it —
        // visible while fast-scrolling the list in the 2026-12-03 video.
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.widthIn(max = 150.dp),
        ) {
            Text(
                surah.nameArabic,
                style = QuranArabicStyle.copy(fontSize = 20.sp, lineHeight = 28.sp),
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                Icons.Filled.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
