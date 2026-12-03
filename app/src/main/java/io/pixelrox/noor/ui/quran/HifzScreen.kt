package io.pixelrox.noor.ui.quran

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.model.Ayah
import io.pixelrox.noor.media.AudioPlayerState
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.theme.QuranArabicStyle
import kotlinx.coroutines.launch

/**
 * Hifz (memorisation) mode: pick a surah + ayah range, flashcards (Arabic
 * shown, tap to reveal the Bengali meaning), a next-ayah quiz, slow audio
 * (0.5x–1x) with 1–10x repeat, and memorised-ayah progress.
 */
@Composable
fun HifzScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = NoorDeps.quranRepository
    val scope = rememberCoroutineScope()

    var surahInput by remember { mutableStateOf("1") }
    var fromInput by remember { mutableStateOf("1") }
    var toInput by remember { mutableStateOf("") }
    var surahNumber by remember { mutableStateOf<Int?>(null) }
    var ayahs by remember { mutableStateOf<List<Ayah>?>(null) }
    var error by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }

    var currentIndex by remember { mutableStateOf(0) }
    var meaningRevealed by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(0.75f) }
    var repeat by remember { mutableStateOf(3) }

    // Quiz state
    var quizAyah by remember { mutableStateOf<Ayah?>(null) }
    var quizOptions by remember { mutableStateOf<List<Ayah>>(emptyList()) }
    var quizAnswered by remember { mutableStateOf<Ayah?>(null) }
    var quizCorrect by remember { mutableStateOf(0) }
    var quizTotal by remember { mutableStateOf(0) }

    val memorised by repository.memorisedAyahs().collectAsState(initial = emptySet())
    val audioState by AudioPlayerState.state.collectAsState()

    val rangeAyahs: List<Ayah> = remember(ayahs, fromInput, toInput) {
        val list = ayahs.orEmpty()
        if (list.isEmpty()) return@remember emptyList()
        val from = fromInput.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val to = toInput.toIntOrNull()?.coerceAtMost(list.size) ?: list.size
        if (from > to) emptyList() else list.filter { it.number in from..to }
    }
    val currentAyah = rangeAyahs.getOrNull(currentIndex)
    val memorisedInSurah = remember(memorised, surahNumber) {
        memorised.count { it.first == surahNumber }
    }

    fun loadSurah() {
        val n = surahInput.toIntOrNull()?.coerceIn(1, 114) ?: return
        scope.launch {
            loading = true
            error = false
            runCatching { repository.getSurah(n) }
                .onSuccess { list ->
                    ayahs = list
                    surahNumber = n
                    toInput = list.size.toString()
                    currentIndex = 0
                    meaningRevealed = false
                    quizAyah = null
                    quizOptions = emptyList()
                }
                .onFailure { error = true }
            loading = false
        }
    }

    // Video 2026-12-03: opening Hifz showed only the "pick a surah" form
    // and a large empty area — it looked broken until "সূরা লোড করুন" was
    // tapped. Surah 1 is pre-filled, so load it immediately on entry; the
    // user can still pick another surah and load that instead.
    LaunchedEffect(Unit) { loadSurah() }

    fun newQuizQuestion() {
        if (rangeAyahs.size < 2) return
        val idx = (0 until rangeAyahs.size - 1).random()
        val question = rangeAyahs[idx]
        val correct = rangeAyahs[idx + 1]
        val distractors = rangeAyahs.filter { it.number != correct.number }
            .shuffled().take(3)
        quizAyah = question
        quizOptions = (distractors + correct).shuffled()
        quizAnswered = null
    }

    Scaffold(topBar = { NoorTopBar(stringResource(R.string.quran_hifz_title), navController) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.quran_hifz_pick_surah), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = surahInput,
                    onValueChange = { surahInput = it.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.quran_hifz_surah_number)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                Button(onClick = ::loadSurah, modifier = Modifier.align(Alignment.CenterVertically)) {
                    Text(stringResource(R.string.quran_hifz_load))
                }
            }
            if (loading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) { CircularProgressIndicator() }
            }
            if (error) {
                Column {
                    Text(stringResource(R.string.quran_error_load))
                    OutlinedButton(onClick = ::loadSurah) { Text(stringResource(R.string.retry)) }
                }
            }

            if (surahNumber == null) {
                Text(stringResource(R.string.quran_hifz_pick_first), style = MaterialTheme.typography.bodyMedium)
                return@Column
            }

            // Range
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fromInput,
                    onValueChange = { fromInput = it.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.quran_hifz_range_from)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = toInput,
                    onValueChange = { toInput = it.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.quran_hifz_range_to)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }

            // Progress
            ayahs?.let { all ->
                val total = all.size
                Text(
                    stringResource(R.string.quran_hifz_progress_text, memorisedInSurah, total),
                    style = MaterialTheme.typography.bodyMedium,
                )
                LinearProgressIndicator(
                    progress = if (total == 0) 0f else memorisedInSurah.toFloat() / total,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Flashcard
            currentAyah?.let { ayah ->
                Text(
                    stringResource(R.string.quran_hifz_progress),
                    style = MaterialTheme.typography.titleMedium,
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            stringResource(R.string.quran_ayah_number, ayah.number),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            ayah.arabic,
                            style = QuranArabicStyle,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (meaningRevealed) {
                            Text(
                                ayah.bengali,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        } else {
                            OutlinedButton(
                                onClick = { meaningRevealed = true },
                                modifier = Modifier.padding(top = 12.dp),
                            ) { Text(stringResource(R.string.quran_hifz_reveal)) }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = {
                            currentIndex = (currentIndex - 1).coerceAtLeast(0)
                            meaningRevealed = false
                        },
                        enabled = currentIndex > 0,
                    ) { Text(stringResource(R.string.quran_hifz_prev)) }
                    OutlinedButton(
                        onClick = {
                            currentIndex = (currentIndex + 1).coerceAtMost(rangeAyahs.lastIndex)
                            meaningRevealed = false
                        },
                        enabled = currentIndex < rangeAyahs.lastIndex,
                    ) { Text(stringResource(R.string.quran_hifz_next)) }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                repository.markMemorised(
                                    surahNumber!!, ayah.number,
                                    (surahNumber!! to ayah.number) !in memorised,
                                )
                            }
                        },
                    ) {
                        Text(
                            stringResource(
                                if ((surahNumber!! to ayah.number) in memorised)
                                    R.string.quran_hifz_memorised
                                else R.string.quran_hifz_mark_memorised,
                            ),
                        )
                    }
                }

                // Audio: slow playback + repeat
                Text(stringResource(R.string.quran_hifz_play), style = MaterialTheme.typography.titleMedium)
                Text("${stringResource(R.string.quran_hifz_speed)}: ${"%.2f".format(speed)}x")
                Slider(
                    value = speed,
                    onValueChange = { speed = it },
                    valueRange = 0.5f..1f,
                    steps = 4,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.quran_hifz_repeat))
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { repeat = (repeat - 1).coerceAtLeast(1) },
                    ) { Icon(Icons.Filled.Remove, contentDescription = null) }
                    Text(stringResource(R.string.quran_hifz_repeat_times, repeat))
                    IconButton(
                        onClick = { repeat = (repeat + 1).coerceAtMost(10) },
                    ) { Icon(Icons.Filled.Add, contentDescription = null) }
                    Button(
                        onClick = {
                            val url = ayah.audioUrl
                                ?: "https://cdn.islamic.network/quran/audio/128/ar.alafasy/${ayah.numberInQuran}.mp3"
                            AudioPlayerState.playSingle(
                                context, url,
                                label = "${stringResource(R.string.quran_ayah_number, ayah.number)}",
                                speed = speed, repeatCount = repeat,
                            )
                        },
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Text(stringResource(R.string.quran_hifz_play))
                    }
                    if (audioState.isPlaying) {
                        IconButton(onClick = { AudioPlayerState.stop(context) }) {
                            Icon(Icons.Filled.Stop, contentDescription = stringResource(R.string.quran_stop))
                        }
                    }
                }
            }

            // Quiz
            Text(stringResource(R.string.quran_hifz_quiz), style = MaterialTheme.typography.titleMedium)
            if (quizTotal > 0) {
                Text(stringResource(R.string.quran_hifz_quiz_score, quizCorrect, quizTotal))
            }
            if (quizAyah == null) {
                OutlinedButton(
                    onClick = ::newQuizQuestion,
                    enabled = rangeAyahs.size >= 2,
                ) { Text(stringResource(R.string.quran_hifz_quiz)) }
            } else {
                val question = quizAyah
                if (question != null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.quran_hifz_quiz_question), style = MaterialTheme.typography.labelLarge)
                        Text(
                            question.arabic,
                            style = QuranArabicStyle,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        )
                        quizOptions.forEach { option ->
                            val isCorrectAnswer =
                                rangeAyahs.getOrNull(rangeAyahs.indexOf(question) + 1)?.number == option.number
                            val wasPicked = quizAnswered?.number == option.number
                            OutlinedButton(
                                onClick = {
                                    if (quizAnswered == null) {
                                        quizAnswered = option
                                        quizTotal++
                                        if (isCorrectAnswer) quizCorrect++
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                enabled = quizAnswered == null,
                            ) {
                                Text(
                                    option.arabic,
                                    style = QuranArabicStyle.copy(fontSize = QuranArabicStyle.fontSize * 0.7f),
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (quizAnswered != null && isCorrectAnswer) {
                                Text(
                                    stringResource(R.string.quran_hifz_quiz_correct),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                            }
                            if (wasPicked && !isCorrectAnswer) {
                                Text(
                                    stringResource(R.string.quran_hifz_quiz_wrong),
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                            }
                        }
                        if (quizAnswered != null) {
                            OutlinedButton(
                                onClick = ::newQuizQuestion,
                                modifier = Modifier.padding(top = 8.dp),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Text(stringResource(R.string.quran_hifz_new_question))
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
