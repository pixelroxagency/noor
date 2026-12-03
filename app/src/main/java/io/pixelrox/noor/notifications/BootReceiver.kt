package io.pixelrox.noor.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Re-schedules all prayer alarms after a reboot or an app update, since
 * AlarmManager alarms do not survive either. Declared in the manifest for
 * BOOT_COMPLETED and MY_PACKAGE_REPLACED.
 */
class BootReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val pending = goAsync()
        scope.launch {
            try {
                AzanScheduler.reschedule(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
