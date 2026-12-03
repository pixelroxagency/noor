package io.pixelrox.noor.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.notifications.NotificationHelper
import io.pixelrox.noor.ui.components.ErrorState
import io.pixelrox.noor.ui.components.LoadingState
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.SectionTitle
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.coroutines.delay

/**
 * Notification panel: next prayer + live countdown, adhan-reminder warning,
 * red warning during a forbidden time, Hijri date, Dua of the Day.
 *
 * Honest delivery note: reminders are delivered on this device by exact
 * alarms, even when the app is closed — there is no server push. If
 * exact-alarm permission is off, the screen prompts the user to enable it;
 * if notifications themselves are off, it prompts for that too.
 */
@Composable
fun NotificationsScreen(navController: NavController) {
    val viewModel: HomeViewModel = viewModel()
    val context = LocalContext.current
    val settings by NoorDeps.settingsRepository.settings.collectAsState(
        initial = NoorDeps.settingsRepository.defaultSettings,
    )
    val day by viewModel.day.collectAsState()
    val tomorrow by viewModel.tomorrow.collectAsState()
    val dua by viewModel.dua.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = LocalDateTime.now()
        }
    }

    var notificationsAllowed by remember {
        mutableStateOf(NotificationHelper.hasPostNotificationsPermission(context))
    }
    var exactAlarmsAllowed by remember {
        mutableStateOf(NotificationHelper.canScheduleExactAlarms(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = granted
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.notifications_title), navController)
        if (loading && day == null) {
            LoadingState(stringResource(R.string.home_loading_times))
            return
        }
        if (error != null && day == null) {
            ErrorState(stringResource(R.string.error_network)) { viewModel.load() }
            return
        }
        val prayerDay = day ?: return
        val next = nextPrayerInfo(prayerDay, tomorrow, now)
        val nowMinutes = now.hour * 60 + now.minute
        val activeForbidden = NoorDeps.prayerRepository.isForbiddenNow(prayerDay, nowMinutes)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            // Exact-alarm permission prompt.
            if (!exactAlarmsAllowed) {
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.notif_exact_alarm_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.notif_exact_alarm_body),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            context.startActivity(
                                NotificationHelper.exactAlarmSettingsIntent(context),
                            )
                            // Re-check when the user comes back.
                            exactAlarmsAllowed = NotificationHelper.canScheduleExactAlarms(context)
                        }) {
                            Text(stringResource(R.string.notif_exact_alarm_button))
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.notif_exact_alarm_ok),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Notification permission prompt (Android 13+).
            if (!notificationsAllowed) {
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.notif_push_permission_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.notif_push_permission_body),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                context.startActivity(
                                    NotificationHelper.notificationSettingsIntent(context),
                                )
                            }
                        }) {
                            Text(stringResource(R.string.notif_push_permission_button))
                        }
                    }
                }
            }

            // Next prayer + live countdown.
            if (next != null) {
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.notif_next_prayer),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(prayerNameRes(next.prayer)),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = formatPrayerTime(timeOf(prayerDay, next.prayer), settings.numerals),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.notif_countdown) + ": " +
                                countdownHms(Duration.between(now, next.dateTime), settings.numerals),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Adhan-reminder warning.
            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.notif_adhan_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (settings.adhanEnabled) {
                                stringResource(
                                    R.string.notif_adhan_on,
                                    settings.adhanVoice,
                                    settings.notifyMinutes,
                                )
                            } else {
                                stringResource(R.string.notif_adhan_off)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (settings.fajrAlarmMinutes > 0) {
                                stringResource(R.string.notif_fajr_alarm, settings.fajrAlarmMinutes)
                            } else {
                                stringResource(R.string.notif_fajr_alarm_off)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            // Red warning during a forbidden time.
            if (activeForbidden != null) {
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.notif_forbidden_warning),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            // Hijri date.
            Spacer(Modifier.height(8.dp))
            SectionTitle(stringResource(R.string.notif_hijri_title))
            Text(
                text = hijriDateLine(prayerDay),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            // Dua of the Day.
            dua?.let { d ->
                Spacer(Modifier.height(8.dp))
                SectionTitle(stringResource(R.string.notif_dua_title))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = d.title(settings.language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (d.arabic.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(text = d.arabic, style = MaterialTheme.typography.bodyLarge)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { navController.navigate(Routes.DUA) }) {
                            Text(stringResource(R.string.home_read_with_meaning))
                        }
                    }
                }
            }

            // How notifications work (honest note).
            Spacer(Modifier.height(8.dp))
            SectionTitle(stringResource(R.string.notif_how_it_works))
            Text(
                text = stringResource(R.string.notif_how_it_works_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}
