package io.pixelrox.noor.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Fires on every prayer alarm scheduled by [AzanScheduler]:
 * - reminder: shows a reminder notification.
 * - azan: shows an ongoing notification and plays the selected adhan voice.
 * - fajr_alarm: shows a stoppable banner notification and plays the adhan.
 * - [NotificationHelper.ACTION_STOP_AZAN]: stops playback and dismisses
 *   the azan / Fajr notifications.
 *
 * Azan audio streams from islamcan.com:
 *   https://www.islamcan.com/audio/adhan/azan{N}.mp3   (N = adhanVoice 1..6)
 * TODO / UNVERIFIED: this URL pattern has not been checked on a live device
 * yet — verify on first run that azan1..azan6.mp3 all exist and play, and
 * replace the base URL if any voice 404s. If streaming fails, the
 * notification is still shown so the prayer is never missed silently.
 */
class PrayerAlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "PrayerAlarmReceiver"

        @Volatile
        private var mediaPlayer: MediaPlayer? = null

        /** Stop any playing adhan (called from the notification Stop action). */
        fun stopAzan() {
            try {
                mediaPlayer?.let {
                    if (it.isPlaying) it.stop()
                    it.release()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping adhan", e)
            } finally {
                mediaPlayer = null
            }
        }

        fun azanUrl(voice: Int): String =
            "https://www.islamcan.com/audio/adhan/azan${voice.coerceIn(1, 6)}.mp3"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        if (intent.action == NotificationHelper.ACTION_STOP_AZAN) {
            stopAzan()
            NotificationHelper.cancelAzanNotifications(appContext)
            return
        }

        val kind = intent.getStringExtra(AzanScheduler.EXTRA_KIND) ?: return
        val prayerKey = intent.getStringExtra(AzanScheduler.EXTRA_PRAYER_KEY) ?: "fajr"
        val timeText = intent.getStringExtra(AzanScheduler.EXTRA_TIME_TEXT) ?: ""
        val prayerName = prayerDisplayName(appContext, prayerKey)

        when (kind) {
            AzanScheduler.KIND_REMINDER -> {
                NotificationHelper.showReminder(appContext, prayerKey, prayerName, timeText)
            }
            AzanScheduler.KIND_AZAN -> {
                NotificationHelper.showAzan(appContext, prayerName)
                scope.launch { playAzan(appContext) }
            }
            AzanScheduler.KIND_FAJR_ALARM -> {
                NotificationHelper.showFajrAlarm(appContext)
                scope.launch { playAzan(appContext) }
            }
        }

        // After any alarm fires, refresh tomorrow's schedule in the
        // background so a missed reschedule never strands the next prayer.
        if (kind == AzanScheduler.KIND_AZAN) {
            scope.launch { runCatching { AzanScheduler.reschedule(appContext) } }
        }
    }

    private suspend fun playAzan(context: Context) {
        val voice = try {
            NoorDeps.settingsRepository.settings.first().adhanVoice
        } catch (e: Exception) {
            Log.w(TAG, "Could not read adhan voice, using 1", e)
            1
        }
        stopAzan()
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                // NOTE: URL pattern unverified on a live device — see class doc.
                setDataSource(azanUrl(voice))
                setOnPreparedListener { it.start() }
                setOnCompletionListener {
                    stopAzan()
                    NotificationHelper.cancelAzanNotifications(context)
                }
                setOnErrorListener { _, _, _ ->
                    Log.w(TAG, "Adhan stream failed: ${azanUrl(voice)}")
                    stopAzan()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
        } catch (e: Exception) {
            Log.w(TAG, "Could not play adhan", e)
            stopAzan()
        }
    }

    private fun prayerDisplayName(context: Context, key: String): String = when (key) {
        "fajr" -> context.getString(R.string.prayer_fajr)
        "sunrise" -> context.getString(R.string.prayer_sunrise)
        "dhuhr" -> context.getString(R.string.prayer_dhuhr)
        "asr" -> context.getString(R.string.prayer_asr)
        "maghrib" -> context.getString(R.string.prayer_maghrib)
        "isha" -> context.getString(R.string.prayer_isha)
        else -> key.replaceFirstChar { it.uppercaseChar() }
    }
}
