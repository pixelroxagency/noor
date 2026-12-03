package io.pixelrox.noor.ui.dua

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import io.pixelrox.noor.data.model.Dua
import io.pixelrox.noor.ui.components.NoorTopBar
import kotlinx.coroutines.launch

/**
 * Dua & Adhkar: category chips (all / morning / evening / Quranic duas /
 * daily / favourites), list with Arabic text, Bengali transliteration
 * (Bengali script in every language, like the web app), title + meaning in
 * the current UI language, repeat count, source citation and a favourite
 * toggle. Tapping a card expands its meaning.
 */
@Composable
fun DuaScreen(navController: NavController) {
    val repository = NoorDeps.duaRepository
    val settings by NoorDeps.settingsRepository.settings.collectAsState(
        initial = NoorDeps.settingsRepository.defaultSettings,
    )
    val lang = settings.language
    val favourites by repository.favouriteIds().collectAsState(initial = emptySet())
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf("all") }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val duas = remember(category, favourites) {
        when (category) {
            "favourites" -> repository.allDuas().filter { it.id in favourites }
            "all" -> repository.allDuas()
            else -> repository.duasByCategory(category)
        }
    }

    Scaffold(
        topBar = { NoorTopBar(stringResource(R.string.dua_title), navController) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { CategoryChip("all", R.string.dua_category_all, category) { category = it } }
                item { CategoryChip("morning", R.string.dua_category_morning, category) { category = it } }
                item { CategoryChip("evening", R.string.dua_category_evening, category) { category = it } }
                item { CategoryChip("quran", R.string.dua_category_quran, category) { category = it } }
                item { CategoryChip("daily", R.string.dua_category_daily, category) { category = it } }
                item { CategoryChip("favourites", R.string.dua_category_favourites, category) { category = it } }
            }

            if (duas.isEmpty()) {
                Text(
                    stringResource(
                        if (category == "favourites") R.string.dua_no_favourites
                        else R.string.dua_empty_category,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(duas, key = { it.id }) { dua ->
                        DuaCard(
                            dua = dua,
                            lang = lang,
                            isFavourite = dua.id in favourites,
                            expanded = expandedId == dua.id,
                            onToggleExpand = {
                                expandedId = if (expandedId == dua.id) null else dua.id
                            },
                            onToggleFavourite = {
                                scope.launch { repository.toggleFavourite(dua.id) }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(
    id: String,
    labelRes: Int,
    selectedCategory: String,
    onSelect: (String) -> Unit,
) {
    FilterChip(
        selected = selectedCategory == id,
        onClick = { onSelect(id) },
        label = { Text(stringResource(labelRes)) },
    )
}

@Composable
private fun DuaCard(
    dua: Dua,
    lang: String,
    isFavourite: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onToggleExpand),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    dua.title(lang),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onToggleFavourite) {
                    Icon(
                        if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = stringResource(
                            if (isFavourite) R.string.dua_remove_favourite
                            else R.string.dua_favourite,
                        ),
                        tint = if (isFavourite) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                dua.arabic,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
            // Bengali-script pronunciation aid — stays Bengali in every language.
            Text(
                dua.transliterationBn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = {},
                    label = { Text(stringResource(R.string.dua_repeat, dua.repeatCount)) },
                )
            }
            Text(
                stringResource(R.string.dua_source, dua.source),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (expanded) {
                Text(
                    stringResource(R.string.dua_meaning),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(dua.meaning(lang), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
