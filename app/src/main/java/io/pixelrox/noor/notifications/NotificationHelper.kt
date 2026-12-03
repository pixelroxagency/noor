package io.pixelrox.noor.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.pixelrox.noor.MainActivity
import io.pixelrox.noor.R

/**
 * Notification channels, builders and permission helpers for prayer
 * reminders, the adhan and the Fajr smart alarm.
 *
 * Delivery model (honest note shown in the app): reminders are delivered by
 * exact alarms ([AzanScheduler]) on this device, even when the app is
 * closed. There is no server push. If exact-alarm permission is off, alarms
 * fall back to inexact ones and may arrive late — the Notifications screen
 * prompts the user to enable it.
 */
object NotificationHelper {

    const val CHANNEL_REMINDER = "noor_prayer_reminder"
    const val CHANNEL_AZAN = "noor_azan"
    const val CHANNEL_FAJR_ALARM = "noor_fajr_alarm"

    const val NOTIFICATION_ID_REMINDER_BASE = 1000
    const val NOTIFICATION_ID_AZAN_BASE = 2000
    const val NOTIFICATION_ID_FAJR_ALARM = 3000

    /** Action used by the "Stop" button on azan / Fajr notifications. */
    const val ACTION_STOP_AZAN = "io.pixelrox.noor.STOP_AZAN"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(
                CHANNEL_REMINDER,
                context.getString(R.string.notif_channel_reminder),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = context.getString(R.string.notif_channel_reminder_desc) },
            NotificationChannel(
                CHANNEL_AZAN,
                context.getString(R.string.notif_channel_azan),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = context.getString(R.string.notif_channel_azan_desc) },
            NotificationChannel(
                CHANNEL_FAJR_ALARM,
                context.getString(R.string.notif_channel_fajr),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notif_channel_fajr_desc)
                setBypassDnd(true)
            },
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun stopAzanIntent(context: Context): PendingIntent {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_STOP_AZAN
        }
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun showReminder(context: Context, prayerKey: String, prayerName: String, timeText: String) {
        createChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(prayerName)
            .setContentText(context.getString(R.string.notif_reminder_text, prayerName, timeText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
            .build()
        notify(context, NOTIFICATION_ID_REMINDER_BASE + prayerKey.hashCode().mod(100), notification)
    }

    fun showAzan(context: Context, prayerName: String) {
        createChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_AZAN)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(prayerName)
            .setContentText(context.getString(R.string.notif_azan_text, prayerName))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(false)
            .setOngoing(true)
            .addAction(
                R.mipmap.ic_launcher,
                context.getString(R.string.notif_stop_azan),
                stopAzanIntent(context),
            )
            .setContentIntent(openAppIntent(context))
            .build()
        val id = NOTIFICATION_ID_AZAN_BASE + prayerName.hashCode().mod(100)
        lastAzanNotificationId = id
        notify(context, id, notification)
    }

    fun showFajrAlarm(context: Context) {
        createChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_FAJR_ALARM)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.notif_fajr_alarm_title))
            .setContentText(context.getString(R.string.notif_fajr_alarm_text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(false)
            .setOngoing(true)
            .addAction(
                R.mipmap.ic_launcher,
                context.getString(R.string.notif_stop_azan),
                stopAzanIntent(context),
            )
            .setContentIntent(openAppIntent(context))
            .build()
        notify(context, NOTIFICATION_ID_FAJR_ALARM, notification)
    }

    fun cancelAzanNotifications(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_FAJR_ALARM)
        lastAzanNotificationId?.let {
            NotificationManagerCompat.from(context).cancel(it)
        }
    }

    /** Id of the most recently shown azan notification (for the Stop action). */
    @Volatile
    var lastAzanNotificationId: Int? = null
        private set

    fun cancelNotification(context: Context, id: Int) {
        NotificationManagerCompat.from(context).cancel(id)
    }

    private fun notify(
        context: Context,
        id: Int,
        notification: android.app.Notification,
    ) {
        if (!hasPostNotificationsPermission(context)) return
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    // ---- Permissions -------------------------------------------------------

    /** POST_NOTIFICATIONS (Android 13+). Below 13 notifications need no runtime permission. */
    fun hasPostNotificationsPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** Exact alarms (Android 12+). Without it AlarmManager exact calls are downgraded. */
    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarm()
    }

    /** System screen where the user can grant exact-alarm permission. */
    fun exactAlarmSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
        }

    /** System screen for the app's notification settings. */
    fun notificationSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
}
