package app.red.filter

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Receives the schedule's own on/off alarms. Not exported. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = Prefs(context)
        if (prefs.scheduleEnabled) {
            when (intent.action) {
                Scheduler.ACTION_ON -> FilterController.turnOn(context, fromBackground = true)
                Scheduler.ACTION_OFF -> FilterController.turnOff(context)
            }
        }
        // Arm the next day's alarm.
        Scheduler.reschedule(context)
    }
}
