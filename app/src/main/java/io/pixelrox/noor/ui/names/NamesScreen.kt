package io.pixelrox.noor.ui.names

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import io.pixelrox.noor.ui.components.PremiumSearchBar

/**
 * Allah's 99 Names (Asma al-Husna) from the Aladhan API: Arabic,
 * transliteration and English meaning.
 *
 * Audio — real human voice, NOT TextToSpeech. The Aladhan asma endpoint
 * carries no audio, and no per-name audio CDN exists, so each reciter is
 * one continuous recording of all 99 Names. The user picks the reciter
 * first (chips at the top), then "Play all 99" plays the whole
 * recitation in that voice. Per-name buttons were removed with the TTS
 * engine: a device voice mispronounces the Names, which is exactly what
 * Boss rejected (2026-12-03).
 *
 * Reciters (both verified 2026-12-03: HTTP 200, audio/mpeg):
 * - Mishary Rashid Al-Afasy, via nurulquran.com (file is named
 *   Al-Asma-ul-Husna-Afasy.mp3, ~4.8 min).
 * - Alternative voice, via archive.org
 *   (asma-ul-husna-99-nama-allah.mp3, ~3.5 min). Its source does not
 *   name the reciter, so it is labelled as an alternative voice, not
 *   with a Qari's name.
 */
private data class AsmaReciter(val id: String, val nameRes: Int, val audioUrl: String)

private val ASMA_RECITERS = listOf(
    AsmaReciter(
        "alafasy",
        R.string.names_reciter_alafasy,
        "https://nq.nurulquran.com/5354/For_playing_Admins/Al-Asma-ul-Husna-Afasy.mp3",
    ),
    AsmaReciter(
        "alt",
        R.string.names_reciter_alt,
        "https://archive.org/download/asma-ul-husna-99-nama-allah/asma-ul-husna-99-nama-allah.mp3",
    ),
)

@Composable
fun NamesScreen(navController: NavController) {
    var names by remember { mutableStateOf<List<AsmaName>?>(null) }
    var error by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var reloadKey by remember { mutableStateOf(0) }
    var reciter by remember { mutableStateOf(ASMA_RECITERS.first()) }
    var playing by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    var audioError by remember { mutableStateOf(false) }
    val player = remember { MediaPlayer() }
    DisposableEffect(Unit) { onDispose { player.release() } }

    fun playAll() {
        audioError = false
        try {
            player.reset()
            player.setDataSource(reciter.audioUrl)
            player.setOnPreparedListener { it.start(); playing = true; started = true }
            player.setOnCompletionListener { playing = false; started = false }
            player.setOnErrorListener { _, _, _ ->
                audioError = true; playing = false; started = false; true
            }
            player.prepareAsync()
        } catch (_: Exception) {
            audioError = true; playing = false; started = false
        }
    }

    fun stopAll() {
        runCatching { player.stop() }
        runCatching { player.reset() }
        playing = false
        started = false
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
                        audioUrl = null, // No per-name audio exists (see note above).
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
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.names_reciter), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ASMA_RECITERS.forEach { r ->
                            FilterChip(
                                selected = reciter.id == r.id,
                                onClick = {
                                    stopAll()
                                    reciter = r
                                },
                                label = { Text(stringResource(r.nameRes)) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            if (playing) {
                                player.pause()
                                playing = false
                            } else if (started) {
                                player.start()
                                playing = true
                            } else {
                                playAll()
                            }
                        }) {
                            Icon(
                                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                            )
                            Text(
                                stringResource(
                                    when {
                                        playing -> R.string.names_pause
                                        started -> R.string.names_resume
                                        else -> R.string.names_play_all
                                    },
                                ),
                            )
                        }
                        if (started || playing) {
                            OutlinedButton(onClick = { stopAll() }) {
                                Icon(Icons.Filled.Stop, contentDescription = null)
                                Text(stringResource(R.string.names_stop))
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.names_reciter_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (audioError) {
                        Text(
                            stringResource(R.string.names_audio_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            PremiumSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.names_search_hint),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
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
                        NameCard(name = name)
                    }
                }
            }
        }
    }
}

@Composable
private fun NameCard(name: AsmaName) {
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
        }
    }
}
