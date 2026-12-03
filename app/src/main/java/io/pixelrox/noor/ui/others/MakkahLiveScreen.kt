package io.pixelrox.noor.ui.others

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.ui.components.NoorTopBar

/**
 * Makkah Live / Madinah Live: WebView loading the Saudi Quran TV /
 * Sunnah TV live streams as YouTube live embeds. Streams load only when
 * the user taps (tap-to-load), so no data is used before then.
 *
 * NOTE: live playback must be verified on a real phone — YouTube live
 * embed IDs change. Makkah uses the widely-shared live embed; no verified
 * YouTube embed ID for the Madinah (Sunnah TV) stream was available, so
 * the Madinah tab loads the live hub page (meccamadinahconnect.com/live)
 * in the WebView instead of a guessed embed ID. If a stream does not
 * load, the fallback button opens that page in the browser.
 */
private const val MAKKAH_EMBED = "https://www.youtube.com/embed/j5a0jTc9S10"
private const val MADINAH_EMBED = "https://meccamadinahconnect.com/live"
private const val FALLBACK_URL = "https://meccamadinahconnect.com/live"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MakkahLiveScreen(navController: NavController) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(0) } // 0 = Makkah, 1 = Madinah
    var loaded by remember { mutableStateOf(false) }
    val url = if (tab == 0) MAKKAH_EMBED else MADINAH_EMBED

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.makkah_title), navController)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { tab = 0; loaded = false },
                modifier = Modifier.weight(1f),
            ) { Text(stringResource(R.string.makkah_tab)) }
            OutlinedButton(
                onClick = { tab = 1; loaded = false },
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
                Button(onClick = { loaded = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.makkah_tap_to_load))
                }
                OutlinedButton(
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FALLBACK_URL)))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.makkah_open_browser))
                }
                Text(
                    stringResource(R.string.makkah_verify_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        webViewClient = WebViewClient()
                        webChromeClient = WebChromeClient()
                        loadUrl(url)
                    }
                },
                update = { webView ->
                    if (webView.url != url) webView.loadUrl(url)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
