package io.pixelrox.noor.ui.quran

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.SurahInfo
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.ErrorState
import io.pixelrox.noor.ui.components.LoadingState
import io.pixelrox.noor.ui.components.NoorTopBar
import kotlinx.coroutines.launch

/**
 * Khatm tracker: 114 surahs, one full read = one khatm. Tapping a surah
 * toggles its read tick (or opens it — the tick is the row's checkbox);
 * the reader also marks a surah read automatically when its last ayah is
 * reached. Reset starts a new khatm.
 */
@Composable
fun KhatmScreen(navController: NavController) {
    val repository = NoorDeps.quranRepository
    val scope = rememberCoroutineScope()
    var surahs by remember { mutableStateOf<List<SurahInfo>?>(null) }
    var error by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    val read by repository.khatmProgress().collectAsState(initial = emptySet())

    fun load() {
        scope.launch {
            error = false
            runCatching { surahs = repository.getSurahList() }
                .onFailure { error = true }
        }
    }

    LaunchedEffect(Unit) { load() }

    val total = 114
    val readCount = read.size

    Scaffold(topBar = { NoorTopBar(stringResource(R.string.quran_khatm_title), navController) }) { padding ->
        when {
            error -> Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                ErrorState(stringResource(R.string.quran_error_load), onRetry = ::load)
            }
            surahs == null -> Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                LoadingState()
            }
            else -> {
                Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            stringResource(R.string.quran_khatm_progress, readCount),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        LinearProgressIndicator(
                            progress = readCount.toFloat() / total,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        )
                        if (readCount >= total) {
                            Text(
                                stringResource(R.string.quran_khatm_complete),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Button(
                            onClick = { showResetDialog = true },
                            modifier = Modifier.padding(top = 8.dp),
                        ) {
                            Text(stringResource(R.string.quran_khatm_reset))
                        }
                    }
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(surahs!!, key = { it.number }) { surah ->
                            val isRead = surah.number in read
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { navController.navigate(Routes.surah(surah.number)) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (isRead) Icons.Filled.CheckCircle else Icons.Filled.Check,
                                    contentDescription = stringResource(
                                        if (isRead) R.string.quran_khatm_read
                                        else R.string.quran_khatm_unread,
                                    ),
                                    tint = if (isRead) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${surah.number}. ${surah.nameEnglish}",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        surah.nameEnglishTranslation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch { repository.toggleSurahRead(surah.number) }
                                    },
                                ) {
                                    Text(
                                        stringResource(
                                            if (isRead) R.string.quran_khatm_read
                                            else R.string.quran_khatm_unread,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.quran_khatm_reset_title)) },
            text = { Text(stringResource(R.string.quran_khatm_reset_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch { repository.resetKhatm() }
                        showResetDialog = false
                    },
                ) { Text(stringResource(R.string.quran_khatm_reset)) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
