package io.pixelrox.noor.ui.others

import android.media.MediaPlayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.ui.components.NoorTopBar
import kotlinx.coroutines.launch

/**
 * Step-by-step prayer learning guide (Hanafi). Each step shows a
 * generated posture illustration (flat silhouette, res/drawable
 * prayer_*.png) at the top of its card and the Arabic phrase to say
 * at that step below the Bengali instruction. Niyyah has no phrase —
 * the intention is silent.
 *
 * Surah Al-Fatihah audio plays from AlQuran Cloud (ar.alafasy) via
 * NoorDeps.quran, ayah by ayah.
 */
private data class LearnStep(
    val titleBn: String,
    val titleEn: String,
    val detailBn: String,
    val imageRes: Int,
    val arabicPhrase: String? = null,
)

private val LEARN_STEPS = listOf(
    LearnStep("নিয়ত", "Intention (Niyyah)", "মনে মনে কোন নামাজ পড়ছেন তা ঠিক করে নিয়ত করুন।", R.drawable.prayer_qiyam),
    LearnStep("তাকবীর", "Takbir", "হাত কান পর্যন্ত তুলে ‘আল্লাহু আকবার’ বলুন।", R.drawable.prayer_takbir, "اَللَّهُ أَكْبَرُ"),
    LearnStep("কিয়াম", "Standing (Qiyam)", "বুকে হাত বেঁধে সানা, সূরা ফাতিহা ও অন্য সূরা পড়ুন।", R.drawable.prayer_qiyam, "سُبْحَانَكَ اللَّهُمَّ وَبِحَمْدِكَ، وَتَبَارَكَ اسْمُكَ، وَتَعَالَى جَدُّكَ، وَلَا إِلَهَ غَيْرُكَ"),
    LearnStep("রুকু", "Bowing (Ruku)", "‘আল্লাহু আকবার’ বলে রুকুতে যান ও তিনবার ‘সুবহানা রব্বিয়াল আজিম’ পড়ুন।", R.drawable.prayer_ruku, "سُبْحَانَ رَبِّيَ الْعَظِيمِ"),
    LearnStep("কাওমা", "Standing up (Qawmah)", "রুকু থেকে উঠে সোজা হয়ে দাঁড়ান।", R.drawable.prayer_qiyam, "سَمِعَ اللَّهُ لِمَنْ حَمِدَهُ، رَبَّنَا لَكَ الْحَمْدُ"),
    LearnStep("সিজদা", "Prostration (Sujood)", "সিজদায় গিয়ে তিনবার ‘সুবহানা রব্বিয়াল আ’লা’ পড়ুন।", R.drawable.prayer_sujood, "سُبْحَانَ رَبِّيَ الْأَعْلَى"),
    LearnStep("বৈঠক", "Sitting (Jalsa)", "দুই সিজদার মাঝে বসুন ও দোয়া পড়ুন।", R.drawable.prayer_jalsa, "رَبِّ اغْفِرْ لِي"),
    LearnStep("তাশাহহুদ", "Tashahhud", "শেষ বৈঠকে তাশাহহুদ, দরুদ ও দোয়া পড়ুন।", R.drawable.prayer_jalsa, "التَّحِيَّاتُ لِلَّهِ وَالصَّلَوَاتُ وَالطَّيِّبَاتُ"),
    LearnStep("সালাম", "Salam", "ডানে ও বামে সালাম ফিরিয়ে নামাজ শেষ করুন।", R.drawable.prayer_jalsa, "السَّلَامُ عَلَيْكُمْ وَرَحْمَةُ اللَّهِ"),
)

@Composable
fun LearnPrayerScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    var playing by remember { mutableStateOf(false) }
    var audioError by remember { mutableStateOf(false) }
    var fatihaStarted by remember { mutableStateOf(false) }
    val player = remember { MediaPlayer() }
    DisposableEffect(Unit) { onDispose { player.release() } }

    fun playFatiha() {
        audioError = false
        scope.launch {
            runCatching {
                val audio = NoorDeps.quran.getSurahAudio(1)
                val urls = audio.data.ayahs.map { it.audio }
                if (urls.isEmpty()) throw IllegalStateException("no audio")
                fatihaStarted = true
                playUrl(player, urls, 0) { playing = it }
            }.onFailure { audioError = true }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.learn_title), navController)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                Text(
                    stringResource(R.string.learn_hanafi_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.learn_fatiha), style = MaterialTheme.typography.titleMedium)
                        Button(onClick = {
                            if (playing) {
                                player.pause()
                                playing = false
                            } else if (fatihaStarted) {
                                player.start()
                                playing = true
                            } else {
                                playFatiha()
                                playing = true
                            }
                        }) {
                            Icon(
                                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                            )
                            Text(
                                if (playing) stringResource(R.string.learn_pause)
                                else stringResource(R.string.learn_play_fatiha),
                            )
                        }
                        if (audioError) {
                            Text(
                                stringResource(R.string.learn_audio_error),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
            itemsIndexed(LEARN_STEPS) { index, step ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Column {
                        // Posture illustration. ContentScale.Fit (not Crop):
                        // the sources are portrait (qiyam), square (takbir)
                        // and landscape (ruku/sujood/jalsa) — Crop at this
                        // height would cut the head or feet off the standing
                        // poses. The image background (#FCF7EB, sampled from
                        // the files) is painted behind it so the letterbox
                        // blends invisibly.
                        Image(
                            painter = painterResource(step.imageRes),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .background(Color(0xFFFCF7EB)),
                        )
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                "${index + 1}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    "${step.titleBn} (${step.titleEn})",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(step.detailBn, style = MaterialTheme.typography.bodyLarge)
                                step.arabicPhrase?.let { phrase ->
                                    Text(
                                        phrase,
                                        style = MaterialTheme.typography.headlineSmall,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Plays [urls] in order, advancing on completion; reports play state. */
private fun playUrl(
    player: MediaPlayer,
    urls: List<String>,
    index: Int,
    onPlayingChange: (Boolean) -> Unit,
) {
    if (index >= urls.size) {
        onPlayingChange(false)
        return
    }
    try {
        player.reset()
        player.setDataSource(urls[index])
        player.setOnPreparedListener { it.start() }
        player.setOnCompletionListener { playUrl(player, urls, index + 1, onPlayingChange) }
        player.setOnErrorListener { _, _, _ -> onPlayingChange(false); true }
        player.prepareAsync()
    } catch (_: Exception) {
        onPlayingChange(false)
    }
}
