package io.pixelrox.noor.ui.hadith

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.HADITH_BOOKS
import io.pixelrox.noor.data.model.Hadith
import io.pixelrox.noor.ui.components.ErrorState
import io.pixelrox.noor.ui.components.LoadingState
import io.pixelrox.noor.ui.components.NoorTopBar
import kotlinx.coroutines.launch

/**
 * Paginated hadith reader, 10 hadiths per page. Shows Arabic + Bengali, or
 * the English translation labelled as a fallback where Bengali is missing
 * (e.g. Nawawi #10), exactly like the web app.
 *
 * Page state is kept locally (the nav arg is the starting page) so
 * prev/next does not grow the back stack. The per-page "Download for
 * offline" button saves the page JSON under filesDir/offline/; when the
 * network fails, a downloaded copy is shown instead with a badge.
 */
@Composable
fun HadithReaderScreen(navController: NavController, bookSlug: String, page: Int) {
    val repository = NoorDeps.hadithRepository
    val book = HADITH_BOOKS.firstOrNull { it.slug == bookSlug } ?: HADITH_BOOKS.first()
    val totalPages = (book.totalHadiths + 9) / 10
    val scope = rememberCoroutineScope()

    var currentPage by remember(bookSlug, page) { mutableStateOf(page.coerceIn(1, totalPages)) }
    var hadiths by remember { mutableStateOf<List<Hadith>?>(null) }
    var fromOffline by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var downloaded by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            hadiths = null
            error = false
            fromOffline = false
            downloaded = runCatching { repository.isPageDownloaded(book.slug, currentPage) }
                .getOrDefault(false)
            runCatching { repository.getPage(book.slug, currentPage) }
                .onSuccess { hadiths = it }
                .onFailure {
                    // Network failed: fall back to a downloaded copy if we have one.
                    val offline = runCatching {
                        repository.getOfflinePage(book.slug, currentPage)
                    }.getOrNull()
                    if (offline != null) {
                        hadiths = offline
                        fromOffline = true
                    } else {
                        error = true
                    }
                }
        }
    }

    LaunchedEffect(book.slug, currentPage) { load() }

    Scaffold(
        topBar = { NoorTopBar(book.nameEnglish, navController) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Header: page position + download button.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.hadith_page_of, currentPage, totalPages),
                    style = MaterialTheme.typography.titleMedium,
                )
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            downloading = true
                            runCatching { repository.downloadPage(book.slug, currentPage) }
                                .onSuccess { downloaded = true }
                            downloading = false
                        }
                    },
                    enabled = !downloading && !downloaded && hadiths != null,
                ) {
                    Icon(
                        if (downloaded) Icons.Filled.DownloadDone else Icons.Filled.Download,
                        contentDescription = null,
                    )
                    Text(
                        stringResource(
                            when {
                                downloaded -> R.string.hadith_downloaded
                                downloading -> R.string.hadith_downloading
                                else -> R.string.hadith_download_page
                            },
                        ),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            if (fromOffline) {
                Text(
                    stringResource(R.string.hadith_offline_copy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                when {
                    error -> ErrorState(
                        message = stringResource(R.string.error_network),
                        onRetry = { load() },
                    )
                    hadiths == null -> LoadingState(stringResource(R.string.hadith_loading))
                    hadiths!!.isEmpty() -> ErrorState(
                        message = stringResource(R.string.hadith_empty),
                        onRetry = { load() },
                    )
                    else -> LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(hadiths!!) { hadith -> HadithCard(hadith) }
                    }
                }
            }
            PageControls(currentPage, totalPages) { currentPage = it }
        }
    }
}

@Composable
private fun PageControls(page: Int, totalPages: Int, onPage: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(onClick = { onPage(page - 1) }, enabled = page > 1) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            Text(stringResource(R.string.hadith_previous), modifier = Modifier.padding(start = 4.dp))
        }
        Text(
            stringResource(R.string.hadith_page_of, page, totalPages),
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = { onPage(page + 1) }, enabled = page < totalPages) {
            Text(stringResource(R.string.hadith_next), modifier = Modifier.padding(end = 4.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
        }
    }
}

@Composable
private fun HadithCard(hadith: Hadith) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.hadith_number, hadith.number),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                hadith.arabic,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
            if (hadith.displayTranslation.isNotBlank()) {
                Text(
                    hadith.displayTranslation,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (hadith.isEnglishFallback) {
                AssistChip(
                    onClick = {},
                    label = { Text(stringResource(R.string.hadith_english_fallback)) },
                )
            }
        }
    }
}
