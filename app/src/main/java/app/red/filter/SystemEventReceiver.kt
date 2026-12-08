package app.red.filter

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restores the filter and schedule after reboots, app updates and clock changes. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Alarms are cleared on reboot and must follow clock / time-zone changes.
        Scheduler.reschedule(context)

        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                val prefs = Prefs(context)
                if (prefs.scheduleEnabled && prefs.startMinutes != prefs.endMinutes) {
                    Scheduler.applyNow(context, fromBackground = true)
                } else if (prefs.enabled) {
                    // The filter was on before the reboot/update; bring it back.
                    FilterController.turnOn(context, fromBackground = true)
                }
            }
        }
    }
}
