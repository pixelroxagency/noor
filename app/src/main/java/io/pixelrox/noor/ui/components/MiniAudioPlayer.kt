package io.pixelrox.noor.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.media.AudioPlayerState
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.navigation.navigateSingleTop

/**
 * Persistent floating audio bar — the fix for "audio keeps playing but
 * there is no way to stop it".
 *
 * Before this, play / pause / stop only existed on the Surah reader (and
 * Hifz) screen. As soon as the user navigated away — Home, Library,
 * anything — the audio kept playing in the foreground service with no
 * in-app control at all. This bar lives in [NoorNavHost]'s bottom bar,
 * above the footer navigation, so it stays visible on EVERY screen while
 * anything is playing or paused, until Stop is tapped:
 *
 * - Play / Pause toggle (resumes a paused surah / single audio).
 * - Stop — ends playback completely and hides the bar.
 * - Tapping the label jumps back to the surah being played.
 *
 * It is driven by the shared [AudioPlayerState]: it appears when a surah
 * or a single audio is loaded (playing or paused) and disappears when the
 * service stops or the queue ends. The 99 Names pronunciation is NOT
 * covered — that uses on-device TextToSpeech on its own screen, not this
 * service, so its stop button stays on the Names screen.
 */
@Composable
fun MiniAudioPlayer(navController: NavController? = null) {
    val context = LocalContext.current
    val audioState by AudioPlayerState.state.collectAsState()

    // Nothing loaded — no bar. After Stop / end-of-queue the service
    // resets to AudioState(), so the bar hides by itself.
    val isActive = audioState.surahNumber != null || audioState.label != null
    if (!isActive) return

    val title = audioState.label
        ?: audioState.surahNumber?.let { surah ->
            stringResource(R.string.audio_mini_surah, surah)
        } ?: stringResource(R.string.quran_playing)
    val subtitle = if (audioState.surahNumber != null && audioState.ayahNumber != null) {
        stringResource(R.string.audio_mini_ayah, audioState.ayahNumber!!)
    } else if (audioState.isPlaying) {
        stringResource(R.string.audio_mini_playing)
    } else {
        stringResource(R.string.audio_mini_paused)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clickable {
                val surah = audioState.surahNumber
                if (surah != null && navController != null) {
                    navController.navigateSingleTop(Routes.surah(surah))
                }
            },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PremiumIconButton(
                icon = if (audioState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(
                    if (audioState.isPlaying) R.string.quran_pause else R.string.quran_resume,
                ),
                onClick = {
                    if (audioState.isPlaying) AudioPlayerState.pause(context)
                    else AudioPlayerState.resume(context)
                },
                size = 48.dp,
                iconSize = 28.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            // Stop — the control users were missing. Big and unmistakable.
            PremiumIconButton(
                icon = Icons.Filled.Stop,
                contentDescription = stringResource(R.string.quran_stop),
                onClick = { AudioPlayerState.stop(context) },
                size = 48.dp,
                iconSize = 28.dp,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.width(4.dp))
        }
    }
}
