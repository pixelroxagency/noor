package io.pixelrox.noor.ui.names

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.AsmaName
import io.pixelrox.noor.ui.components.ErrorState
import io.pixelrox.noor.ui.components.LoadingState
import io.pixelrox.noor.ui.components.NoorTopBar
import java.util.Locale

/**
 * Allah's 99 Names (Asma al-Husna) from the Aladhan API: Arabic,
 * transliteration and English meaning, with per-name pronunciation audio.
 *
 * Audio note: the Aladhan asma endpoint carries NO audio URL, and no
 * reliable per-name audio CDN for the 99 Names was found to depend on, so
 * pronunciation is spoken on-device with Android [TextToSpeech] in the
 * Arabic locale ([Locale("ar")]) — the same approach the web app's audio
 * feature falls back to when no recording exists. If the device has no
 * Arabic TTS voice installed, the play button is disabled and a note is
 * shown; the user can install one from the system TTS settings.
 */
@Composable
fun NamesScreen(navController: NavController) {
    val context = LocalContext.current
    var names by remember { mutableStateOf<List<AsmaName>?>(null) }
    var error by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var reloadKey by remember { mutableStateOf(0) }
    var ttsReady by remember { mutableStateOf(false) }
    var tts: TextToSpeech? by remember { mutableStateOf(null) }

    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = engine.setLanguage(Locale("ar"))
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
        tts = engine
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }

    LaunchedEffect(reloadKey) {
        names = null
        error = false
        runCatching { NoorDeps.aladhan.getAsmaAlHusna() }
            .onSuccess { response ->
                names = response.data.mapIndexed { index, dto ->
                    AsmaName(
                        number = index + 1,
                        arabic = dto.name,
                        transliteration = dto.transliteration,
                        meaningEn = dto.en.meaning,
                        audioUrl = null, // Aladhan provides no audio URL (see note above).
                    )
                }
            }
            .onFailure { error = true }
    }

    val filtered = remember(names, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) names.orEmpty()
        else names.orEmpty().filter {
            it.transliteration.lowercase().contains(q) ||
                it.meaningEn.lowercase().contains(q) ||
                it.number.toString() == q
        }
    }

    Scaffold(
        topBar = { NoorTopBar(stringResource(R.string.names_title), navController) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.names_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Text(
                stringResource(R.string.names_tts_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (!ttsReady && names != null) {
                Text(
                    stringResource(R.string.names_tts_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            when {
                error -> ErrorState(
                    message = stringResource(R.string.error_network),
                    onRetry = { reloadKey++ },
                )
                names == null -> LoadingState(stringResource(R.string.names_loading))
                filtered.isEmpty() -> Text(
                    stringResource(R.string.names_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.number }) { name ->
                        NameCard(
                            name = name,
                            ttsReady = ttsReady,
                            onPlay = {
                                tts?.speak(
                                    name.arabic,
                                    TextToSpeech.QUEUE_FLUSH,
                                    null,
                                    "asma_${name.number}",
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NameCard(name: AsmaName, ttsReady: Boolean, onPlay: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.names_number, name.number),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    name.arabic,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(name.transliteration, style = MaterialTheme.typography.titleMedium)
                Text(
                    name.meaningEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onPlay, enabled = ttsReady) {
                Icon(
                    Icons.Filled.VolumeUp,
                    contentDescription = stringResource(R.string.names_listen),
                    tint = if (ttsReady) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
