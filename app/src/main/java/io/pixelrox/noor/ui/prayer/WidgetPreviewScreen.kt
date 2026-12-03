package io.pixelrox.noor.ui.prayer

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.widget.RemoteViews
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.ui.components.ErrorState
import io.pixelrox.noor.ui.components.LoadingState
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.SectionTitle
import io.pixelrox.noor.ui.home.HomeViewModel
import io.pixelrox.noor.ui.home.countdownHms
import io.pixelrox.noor.ui.home.formatPrayerTime
import io.pixelrox.noor.ui.home.nextPrayerInfo
import io.pixelrox.noor.ui.home.prayerNameRes
import io.pixelrox.noor.ui.theme.NoorGold
import io.pixelrox.noor.widget.NoorWidget
import io.pixelrox.noor.widget.NoorWidgetReceiver
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Live preview of the home-screen widget inside a phone frame, using the
 * real prayer times, plus add-to-home-screen guidance. The "Add widget"
 * button uses the system pin request (Android 8+); on older devices, or if
 * the launcher declines, the manual steps below apply.
 *
 * Pin-request fix: the old code passed a null preview to
 * requestPinAppWidget(), so several launchers showed a blank pin dialog
 * and the request silently failed. It now passes a real RemoteViews
 * preview (the same placeholder the system uses on placement) and checks
 * isRequestPinAppWidgetSupported first, with a visible message — not just
 * a toast — when the launcher cannot pin.
 */
@Composable
fun WidgetPreviewScreen(navController: NavController) {
    val viewModel: HomeViewModel = viewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pinMessage by remember { mutableStateOf<String?>(null) }
    val settings by io.pixelrox.noor.data.NoorDeps.settingsRepository.settings.collectAsState(
        initial = io.pixelrox.noor.data.NoorDeps.settingsRepository.defaultSettings,
    )
    val day by viewModel.day.collectAsState()
    val tomorrow by viewModel.tomorrow.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = LocalDateTime.now()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.widget_title), navController)
        if (loading && day == null) {
            LoadingState(stringResource(R.string.widget_loading))
            return
        }
        if (error != null && day == null) {
            ErrorState(stringResource(R.string.error_network)) { viewModel.load() }
            return
        }
        val prayerDay = day ?: return
        val next = nextPrayerInfo(prayerDay, tomorrow, now)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.widget_preview_label),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(12.dp))

            // Phone frame.
            Box(
                modifier = Modifier
                    .width(300.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .border(3.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp),
            ) {
                // The widget itself (dark green, as on the home screen).
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(io.pixelrox.noor.ui.theme.NoorNight)
                        .padding(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = NoorGold,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (next != null) {
                        Text(
                            text = stringResource(R.string.widget_next_prayer) + ": " +
                                stringResource(prayerNameRes(next.prayer)),
                            style = MaterialTheme.typography.titleLarge,
                            color = androidx.compose.ui.graphics.Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "in " + countdownHms(
                                Duration.between(now, next.dateTime),
                                settings.numerals,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = NoorGold,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.widget_next_prayer),
                            style = MaterialTheme.typography.titleLarge,
                            color = androidx.compose.ui.graphics.Color.White,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.widget_fajr_label) + " " +
                                formatPrayerTime(prayerDay.fajr, settings.numerals),
                            style = MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.widget_maghrib_label) + " " +
                                formatPrayerTime(prayerDay.maghrib, settings.numerals),
                            style = MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.ui.graphics.Color.White,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val activity = context as? Activity
                    if (activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                        pinMessage = context.getString(R.string.widget_add_hint)
                        return@Button
                    }
                    val manager = activity.getSystemService(AppWidgetManager::class.java)
                    val provider = ComponentName(activity, NoorWidgetReceiver::class.java)
                    if (!manager.isRequestPinAppWidgetSupported) {
                        pinMessage = context.getString(R.string.widget_pin_unsupported)
                        return@Button
                    }
                    // A real preview: with a null preview several launchers
                    // show a blank pin dialog and the request fails.
                    val preview = RemoteViews(activity.packageName, R.layout.widget_initial)
                    val pinned = manager.requestPinAppWidget(provider, preview, null)
                    pinMessage = if (pinned) {
                        context.getString(R.string.widget_pin_requested)
                    } else {
                        context.getString(R.string.widget_add_hint)
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Text(stringResource(R.string.widget_add_button))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        runCatching { NoorWidget().updateAll(context) }
                        Toast.makeText(
                            context,
                            context.getString(R.string.widget_refreshed),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Text(stringResource(R.string.widget_refresh_button))
            }
            pinMessage?.let { message ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.widget_shows),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(Modifier.height(8.dp))
            SectionTitle(stringResource(R.string.widget_how_title))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = stringResource(R.string.widget_step_1), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(text = stringResource(R.string.widget_step_2), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(text = stringResource(R.string.widget_step_3), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(text = stringResource(R.string.widget_step_4), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
