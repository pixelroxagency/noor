package io.pixelrox.noor.ui.others

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.ui.components.NoorTopBar

/**
 * Makkah Live / Madinah Live — played INSIDE the app with ExoPlayer
 * (Media3), no WebView and no YouTube. The streams are the official
 * Saudi Broadcasting Authority feeds (Quran TV from Makkah, Sunnah TV
 * from Madinah) served as HLS.
 *
 * URLs verified 2026-12-03: both return HTTP 200 with a valid HLS
 * master playlist (checked live from this machine). The old
 * m.live.net.sa direct URLs are dead (HTTP 404) and every live site
 * embeds YouTube — that is why the previous WebView showed YouTube's
 * "Video player configuration" error 153. Do not go back to YouTube.
 *
 * Tap-to-load: nothing streams until the user taps, so no data is used
 * before then. If a stream fails, an error with a Retry button shows.
 */
private const val MAKKAH_HLS = "https://cdn-globecast.akamaized.net/live/eds/saudi_quran/hls_roku/index.m3u8"
private const val MADINAH_HLS = "https://cdn-globecast.akamaized.net/live/eds/saudi_sunnah/hls_roku/index.m3u8"

@Composable
fun MakkahLiveScreen(navController: NavController) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(0) } // 0 = Makkah, 1 = Madinah
    var loaded by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    val url = if (tab == 0) MAKKAH_HLS else MADINAH_HLS

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    loadError = true
                }
            })
        }
    }
    DisposableEffect(Unit) { onDispose { player.release() } }

    fun loadStream() {
        loadError = false
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        player.playWhenReady = true
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.makkah_title), navController)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { tab = 0; loaded = false; loadError = false },
                modifier = Modifier.weight(1f),
            ) { Text(stringResource(R.string.makkah_tab)) }
            OutlinedButton(
                onClick = { tab = 1; loaded = false; loadError = false },
                modifier = Modifier.weight(1f),
            ) { Text(stringResource(R.string.makkah_madinah_tab)) }
        }
        if (!loaded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Button(
                    onClick = { loaded = true; loadStream() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.makkah_tap_to_load))
                }
                Text(
                    stringResource(R.string.makkah_verify_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (loadError) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(R.string.makkah_error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                Button(
                    onClick = { loadStream() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.retry))
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = true
                    }
                },
                update = { view ->
                    // Tab switched while loaded: point the same player at
                    // the other city's stream.
                    if (player.currentMediaItem?.localConfiguration?.uri.toString() != url) {
                        loadStream()
                    }
                    view.player = player
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
