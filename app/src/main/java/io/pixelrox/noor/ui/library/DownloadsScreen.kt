package io.pixelrox.noor.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.OfflineItem
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.NoorTopBar
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/**
 * Library's offline-downloads list: saved surah text, hadith pages and
 * surah audio, with sizes and delete buttons. Downloads are optional —
 * nothing is downloaded automatically; the empty state says so.
 */
@Composable
fun DownloadsScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = NoorDeps.downloadRepository
    val scope = rememberCoroutineScope()
    val items by repository.offlineItems().collectAsState(initial = emptyList())
    var copiedMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(topBar = { NoorTopBar(stringResource(R.string.quran_downloads_title), navController) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Text(
                stringResource(R.string.quran_downloads_note),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            copiedMessage?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            if (items.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.quran_downloads_empty),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items, key = { it.id }) { item ->
                        DownloadRow(
                            item = item,
                            onOpen = {
                                when {
                                    item.id.startsWith("surah:") -> {
                                        item.id.removePrefix("surah:").toIntOrNull()?.let { n ->
                                            navController.navigate(Routes.surah(n))
                                        }
                                    }
                                    item.id.startsWith("audio:") -> {
                                        item.id.removePrefix("audio:").toIntOrNull()?.let { n ->
                                            navController.navigate(Routes.surah(n))
                                        }
                                    }
                                }
                            },
                            onDelete = {
                                scope.launch { repository.deleteItem(item.id) }
                            },
                            onCopyToDownloads = {
                                val surah = item.id.removePrefix("audio:").toIntOrNull()
                                if (surah != null) {
                                    scope.launch {
                                        val count = repository.copyAudioToPublicDownloads(surah)
                                        copiedMessage = context.getString(
                                            R.string.quran_downloads_copied, count,
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(
    item: OfflineItem,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onCopyToDownloads: () -> Unit,
) {
    val dateText = remember(item.downloadedAtMillis) {
        DateTimeFormatter.ofPattern("dd MMM yyyy")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(item.downloadedAtMillis))
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when (item.kind) {
                        "audio" -> Icons.Filled.Audiotrack
                        else -> Icons.Filled.MenuBook
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${kindLabel(item.kind)} · ${formatBytes(item.sizeBytes)} · $dateText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.quran_downloads_delete),
                    )
                }
            }
            Row(modifier = Modifier.padding(top = 8.dp)) {
                OutlinedButton(onClick = onOpen) {
                    Text(stringResource(R.string.quran_downloads_open))
                }
                if (item.kind == "audio") {
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = onCopyToDownloads) {
                        Text(stringResource(R.string.quran_downloads_copy))
                    }
                }
            }
        }
    }
}

@Composable
private fun kindLabel(kind: String): String = stringResource(
    when (kind) {
        "audio" -> R.string.quran_downloads_kind_audio
        "hadith" -> R.string.quran_downloads_kind_hadith
        else -> R.string.quran_downloads_kind_surah
    },
)

/** Human-readable file size (B / KB / MB). */
private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}
