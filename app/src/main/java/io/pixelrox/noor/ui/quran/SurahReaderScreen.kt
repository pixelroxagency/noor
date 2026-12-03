package io.pixelrox.noor.ui.quran

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.QuranRepository
import io.pixelrox.noor.data.model.Ayah
import io.pixelrox.noor.data.model.SurahInfo
import io.pixelrox.noor.media.AudioPlayerState
import io.pixelrox.noor.ui.components.ErrorState
import io.pixelrox.noor.ui.components.LoadingState
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.theme.QuranArabicStyle
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/**
 * Surah reader: Arabic (Uthmani) + Bengali per ayah, per-ayah audio with
 * auto-advance and highlight, expandable tafsir, word-by-word view,
 * bookmarks, ayah notes, offline downloads, last-read saving and khatm
 * marking on completion.
 */
@OptIn(FlowPreview::class)
@Composable
fun SurahReaderScreen(navController: NavController, surahNumber: Int, targetAyah: Int = 0) {
    val context = LocalContext.current
    val repository = NoorDeps.quranRepository
    val downloadRepository = NoorDeps.downloadRepository
    val scope = rememberCoroutineScope()

    var ayahs by remember { mutableStateOf<List<Ayah>?>(null) }
    var surahInfo by remember { mutableStateOf<SurahInfo?>(null) }
    var error by remember { mutableStateOf(false) }
    var showWordByWord by remember { mutableStateOf(false) }
    var wordByWord by remember { mutableStateOf<Map<String, io.pixelrox.noor.data.api.VerseDto>>(emptyMap()) }
    var wordByWordLoading by remember { mutableStateOf(false) }
    var downloadState by remember { mutableStateOf<DownloadUiState>(DownloadUiState.Idle) }
    var audioDownloadProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var hasOfflineText by remember { mutableStateOf(false) }
    var hasOfflineAudio by remember { mutableStateOf(false) }
    var noteAyah by remember { mutableStateOf<Ayah?>(null) }

    val bookmarks by repository.bookmarkedAyahs().collectAsState(initial = emptySet())
    val audioState by AudioPlayerState.state.collectAsState()
    val listState = rememberLazyListState()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    // Tafsir cache: ayah number -> loaded result (null while loading is tracked separately).
    val tafsirTexts = remember { mutableStateMapOf<Int, QuranRepository.TafsirResult>() }
    val tafsirLoading = remember { mutableStateMapOf<Int, Boolean>() }
    val tafsirExpanded = remember { mutableStateMapOf<Int, Boolean>() }

    fun load() {
        scope.launch {
            error = false
            runCatching {
                surahInfo = repository.getSurahInfo(surahNumber)
                ayahs = repository.getSurah(surahNumber)
                hasOfflineText = downloadRepository.hasOfflineSurah(surahNumber)
                hasOfflineAudio = downloadRepository.hasOfflineAudio(surahNumber)
            }.onFailure { error = true }
        }
    }

    LaunchedEffect(surahNumber) { load() }

    // Jump to the last-read ayah ONCE, when the surah first loads.
    // (Video 2026-12-03: the reader opened with a large empty gap above
    // Ayah 1. Re-running scrollToItem on every ayahs recomposition could
    // yank the list after it had already settled, so this now runs once.)
    // A search can pass a target ayah instead: then the reader opens
    // scrolled straight to that ayah, not to the last-read one.
    var jumpedToLastRead by remember { mutableStateOf(false) }
    LaunchedEffect(ayahs) {
        if (jumpedToLastRead) return@LaunchedEffect
        val list = ayahs ?: return@LaunchedEffect
        jumpedToLastRead = true
        if (targetAyah in 1..list.size) {
            val index = targetAyah - 1
            if (index > 0) listState.scrollToItem(index)
            return@LaunchedEffect
        }
        val (lastSurah, lastAyah) = runCatching { repository.getLastRead() }
            .getOrNull() ?: (1 to 1)
        if (lastSurah == surahNumber) {
            val index = (lastAyah - 1).coerceIn(0, list.lastIndex)
            if (index > 0) listState.scrollToItem(index)
        }
    }

    // Save last-read as the user scrolls, and mark the surah read for khatm
    // once the final ayah is on screen.
    LaunchedEffect(listState, ayahs) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .debounce(600)
            .collect { index ->
                val list = ayahs ?: return@collect
                if (list.isEmpty() || index !in list.indices) return@collect
                scope.launch {
                    repository.saveLastRead(surahNumber, list[index].number)
                    val visible = listState.layoutInfo.visibleItemsInfo
                    if (visible.any { it.index == list.lastIndex }) {
                        repository.markSurahRead(surahNumber)
                    }
                }
            }
    }

    val title = surahInfo?.let { "${it.number}. ${it.nameEnglish}" }
        ?: stringResource(R.string.quran_surah_of, surahNumber)

    Scaffold(topBar = { NoorTopBar(title, navController) }) { padding ->
        when {
            error -> Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                ErrorState(stringResource(R.string.quran_error_load), onRetry = ::load)
            }
            ayahs == null -> LoadingState()
            else -> {
                val list = ayahs!!
                Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                    // ---- header: playback / download controls
                    // No separate Bismillah line: the Uthmani ayah text for
                    // Ayah 1 already starts with the Bismillah (video
                    // 2026-12-03, Surah 108: it appeared twice — once as
                    // this header and once inside Ayah 1). Surah 1 is
                    // unaffected: its Ayah 1 IS the Bismillah.
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val playingThisSurah =
                                audioState.isPlaying && audioState.surahNumber == surahNumber
                            Button(
                                onClick = {
                                    if (playingThisSurah) {
                                        AudioPlayerState.pause(context)
                                    } else if (audioState.surahNumber == surahNumber &&
                                        audioState.ayahNumber != null
                                    ) {
                                        AudioPlayerState.resume(context)
                                    } else {
                                        playSurahFrom(context, downloadRepository, surahNumber, list, 0)
                                    }
                                },
                            ) {
                                Icon(
                                    if (playingThisSurah) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    stringResource(
                                        if (playingThisSurah) R.string.quran_pause
                                        else R.string.quran_play_surah,
                                    ),
                                )
                            }
                            // FilledTonalIconButton (not a bare IconButton):
                            // the bare Stop icon rendered as a tiny solid
                            // black square with no visible button around it.
                            FilledTonalIconButton(onClick = { AudioPlayerState.stop(context) }) {
                                Icon(Icons.Filled.Stop, contentDescription = stringResource(R.string.quran_stop))
                            }
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(
                                onClick = { showWordByWord = !showWordByWord },
                            ) {
                                Text(stringResource(R.string.quran_word_by_word))
                            }
                        }
                        // Both buttons share the row equally (weight 1f, one
                        // line each). Before this, their long Bengali labels
                        // measured at intrinsic width, so the second button
                        // was pushed off the right edge of the screen and the
                        // first button wrapped to two lines (video 2026-12-03).
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        downloadState = DownloadUiState.Working
                                        runCatching {
                                            downloadRepository.downloadSurah(surahNumber)
                                        }.onSuccess {
                                            hasOfflineText = true
                                            downloadState = DownloadUiState.DoneText
                                        }.onFailure {
                                            downloadState = DownloadUiState.Failed
                                        }
                                    }
                                },
                                enabled = !hasOfflineText,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    stringResource(
                                        if (hasOfflineText) R.string.quran_downloaded_text
                                        else R.string.quran_download_text,
                                    ),
                                    maxLines = 1,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        audioDownloadProgress = 0 to list.size
                                        runCatching {
                                            downloadRepository.downloadSurahAudio(surahNumber) { done, total ->
                                                mainHandler.post { audioDownloadProgress = done to total }
                                            }
                                        }.onSuccess {
                                            hasOfflineAudio = true
                                            audioDownloadProgress = null
                                            downloadState = DownloadUiState.DoneAudio
                                        }.onFailure {
                                            audioDownloadProgress = null
                                            downloadState = DownloadUiState.Failed
                                        }
                                    }
                                },
                                enabled = !hasOfflineAudio && audioDownloadProgress == null,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    stringResource(
                                        if (hasOfflineAudio) R.string.quran_downloaded_audio
                                        else R.string.quran_download_audio,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                        audioDownloadProgress?.let { (done, total) ->
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                Text(stringResource(R.string.quran_downloading, done, total))
                                LinearProgressIndicator(
                                    progress = done.toFloat() / total.coerceAtLeast(1),
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                )
                            }
                        }
                        when (downloadState) {
                            DownloadUiState.DoneText ->
                                Text(stringResource(R.string.quran_downloaded_text), modifier = Modifier.padding(top = 4.dp))
                            DownloadUiState.DoneAudio ->
                                Text(stringResource(R.string.quran_downloaded_audio), modifier = Modifier.padding(top = 4.dp))
                            DownloadUiState.Failed ->
                                Text(stringResource(R.string.quran_download_failed), modifier = Modifier.padding(top = 4.dp))
                            else -> Unit
                        }
                        if (hasOfflineText) {
                            AssistChip(
                                onClick = {},
                                label = { Text(stringResource(R.string.quran_offline_badge)) },
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }

                    // ---- ayahs
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(list, key = { _, ayah -> ayah.number }) { _, ayah ->
                            val isPlaying =
                                audioState.isPlaying &&
                                    audioState.surahNumber == surahNumber &&
                                    audioState.ayahNumber == ayah.number
                            AyahCard(
                                ayah = ayah,
                                isPlaying = isPlaying,
                                isBookmarked = (surahNumber to ayah.number) in bookmarks,
                                showWordByWord = showWordByWord,
                                words = wordByWord["$surahNumber:${ayah.number}"]?.words,
                                tafsir = tafsirTexts[ayah.number],
                                tafsirLoading = tafsirLoading[ayah.number] == true,
                                tafsirExpanded = tafsirExpanded[ayah.number] == true,
                                onPlay = {
                                    if (isPlaying) AudioPlayerState.pause(context)
                                    else playSurahFrom(
                                        context, downloadRepository, surahNumber, list,
                                        list.indexOf(ayah),
                                    )
                                },
                                onToggleBookmark = {
                                    scope.launch { repository.toggleBookmark(surahNumber, ayah.number) }
                                },
                                onToggleTafsir = {
                                    val expanded = tafsirExpanded[ayah.number] != true
                                    tafsirExpanded[ayah.number] = expanded
                                    if (expanded && tafsirTexts[ayah.number] == null &&
                                        tafsirLoading[ayah.number] != true
                                    ) {
                                        tafsirLoading[ayah.number] = true
                                        scope.launch {
                                            runCatching {
                                                repository.getTafsirWithSource(surahNumber, ayah.number)
                                            }.onSuccess { result ->
                                                if (result != null) tafsirTexts[ayah.number] = result
                                            }
                                            tafsirLoading[ayah.number] = false
                                        }
                                    }
                                },
                                onEditNote = { noteAyah = ayah },
                                onPlayWord = { url ->
                                    AudioPlayerState.playSingle(context, url)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    // Load word-by-word data when the toggle is switched on.
    LaunchedEffect(showWordByWord) {
        if (showWordByWord && wordByWord.isEmpty()) {
            wordByWordLoading = true
            runCatching { repository.getWordByWord(surahNumber) }
                .onSuccess { verses -> wordByWord = verses.associateBy { it.verseKey } }
            wordByWordLoading = false
        }
    }

    // Note editor dialog.
    noteAyah?.let { ayah ->
        NoteDialog(
            surahNumber = surahNumber,
            ayah = ayah,
            repository = repository,
            onDismiss = { noteAyah = null },
        )
    }
}

private sealed interface DownloadUiState {
    data object Idle : DownloadUiState
    data object Working : DownloadUiState
    data object DoneText : DownloadUiState
    data object DoneAudio : DownloadUiState
    data object Failed : DownloadUiState
}

/**
 * Builds the play queue for a surah, preferring downloaded MP3s when they
 * exist and falling back to the streaming Alafasy URLs.
 */
private fun playSurahFrom(
    context: android.content.Context,
    downloadRepository: io.pixelrox.noor.data.DownloadRepository,
    surahNumber: Int,
    ayahs: List<Ayah>,
    startIndex: Int,
) {
    val urls = ayahs.map { ayah ->
        downloadRepository.localAudioUri(surahNumber, ayah.number)?.toString()
            ?: ayah.audioUrl
            ?: "https://cdn.islamic.network/quran/audio/128/ar.alafasy/${ayah.numberInQuran}.mp3"
    }
    AudioPlayerState.playSurah(
        context = context,
        surahNumber = surahNumber,
        audioUrls = urls,
        ayahNumbers = ayahs.map { it.number },
        startIndex = startIndex.coerceIn(0, ayahs.lastIndex),
    )
}

@Composable
private fun AyahCard(
    ayah: Ayah,
    isPlaying: Boolean,
    isBookmarked: Boolean,
    showWordByWord: Boolean,
    words: List<io.pixelrox.noor.data.api.WordDto>?,
    tafsir: QuranRepository.TafsirResult?,
    tafsirLoading: Boolean,
    tafsirExpanded: Boolean,
    onPlay: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleTafsir: () -> Unit,
    onEditNote: () -> Unit,
    onPlayWord: (String) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .then(
                if (isPlaying) Modifier.background(
                    MaterialTheme.colorScheme.primaryContainer,
                    CardDefaults.shape,
                ) else Modifier,
            ),
        colors = CardDefaults.cardColors(
            containerColor = if (isPlaying) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.quran_ayah_number, ayah.number),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onPlay) {
                    Icon(
                        if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.quran_pause else R.string.quran_play_ayah,
                        ),
                    )
                }
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = stringResource(
                            if (isBookmarked) R.string.quran_bookmark_remove
                            else R.string.quran_bookmark_add,
                        ),
                    )
                }
                IconButton(onClick = onEditNote) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.quran_note))
                }
            }
            Text(
                ayah.arabic,
                style = QuranArabicStyle,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
            if (ayah.bengali.isNotBlank()) {
                Text(
                    ayah.bengali,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (showWordByWord && words != null) {
                WordByWordRow(words = words, onPlayWord = onPlayWord)
            }
            // Tafsir
            TextButton(onClick = onToggleTafsir) {
                Text(stringResource(R.string.quran_tafsir))
                Icon(
                    if (tafsirExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                )
            }
            if (tafsirExpanded) {
                when {
                    tafsirLoading -> CircularProgressIndicator(modifier = Modifier.padding(8.dp))
                    tafsir == null -> Text(
                        stringResource(R.string.quran_tafsir_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    else -> {
                        Text(
                            stringResource(
                                if (tafsir.source == QuranRepository.TafsirSource.BENGALI)
                                    R.string.quran_tafsir_source_bengali
                                else R.string.quran_tafsir_source_english,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            tafsir.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordByWordRow(
    words: List<io.pixelrox.noor.data.api.WordDto>,
    onPlayWord: (String) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        words.forEach { word ->
            val audioUrl = word.audio?.url?.let { raw ->
                if (raw.startsWith("http")) raw else "https://verses.quran.com/$raw"
            }
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
                onClick = { audioUrl?.let(onPlayWord) },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        word.textUthmani.orEmpty(),
                        style = QuranArabicStyle.copy(
                            fontSize = QuranArabicStyle.fontSize * 0.8f,
                            lineHeight = QuranArabicStyle.lineHeight * 0.8f,
                        ),
                    )
                    word.transliteration?.text?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                    word.translation?.text?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteDialog(
    surahNumber: Int,
    ayah: Ayah,
    repository: QuranRepository,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    LaunchedEffect(surahNumber, ayah.number) {
        text = repository.getNote(surahNumber, ayah.number).orEmpty()
        loaded = true
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.quran_note)) },
        text = {
            Column {
                Text(stringResource(R.string.quran_ayah_number, ayah.number))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; saved = false },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.quran_note_hint)) },
                    enabled = loaded,
                )
                if (saved) {
                    Text(
                        stringResource(R.string.quran_note_saved),
                        modifier = Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    scope.launch {
                        repository.saveNote(surahNumber, ayah.number, text)
                        saved = true
                        onDismiss()
                    }
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
