package app.red.filter

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Daily on/off schedule using two AlarmManager alarms. Nothing runs between alarms,
 * so the schedule costs essentially no battery. Each alarm re-arms itself for the next day.
 */
object Scheduler {

    const val ACTION_ON = "app.red.filter.action.SCHEDULE_ON"
    const val ACTION_OFF = "app.red.filter.action.SCHEDULE_OFF"
    private const val RC_ON = 10
    private const val RC_OFF = 11

    /** Exact alarms need user consent on Android 12+ (granted by default on 12L and below). */
    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return am.canScheduleExactAlarms()
    }

    /** Cancels and re-creates both alarms from the saved settings. Safe to call any time. */
    fun reschedule(context: Context) {
        val app = context.applicationContext
        val am = app.getSystemService(AlarmManager::class.java) ?: return
        val prefs = Prefs(app)
        val on = pendingIntent(app, ACTION_ON, RC_ON)
        val off = pendingIntent(app, ACTION_OFF, RC_OFF)
        am.cancel(on)
        am.cancel(off)
        if (!prefs.scheduleEnabled || prefs.startMinutes == prefs.endMinutes) return

        val now = ZonedDateTime.now()
        setAlarm(app, am, ScheduleMath.nextOccurrence(prefs.startMinutes, now), on)
        setAlarm(app, am, ScheduleMath.nextOccurrence(prefs.endMinutes, now), off)
    }

    /** Puts the filter into the state the schedule says it should be in right now. */
    fun applyNow(context: Context, fromBackground: Boolean) {
        val prefs = Prefs(context)
        if (!prefs.scheduleEnabled || prefs.startMinutes == prefs.endMinutes) return
        val minute = ScheduleMath.minuteOfDay(LocalTime.now())
        // Both calls are idempotent, and the service may not be running even if the saved
        // state says "on" (e.g. right after a reboot), so don't skip based on prefs.enabled.
        if (ScheduleMath.isActive(minute, prefs.startMinutes, prefs.endMinutes)) {
            FilterController.turnOn(context, fromBackground)
        } else {
            FilterController.turnOff(context)
        }
    }

    private fun setAlarm(context: Context, am: AlarmManager, time: ZonedDateTime, pi: PendingIntent) {
        val millis = time.toInstant().toEpochMilli()
        try {
            if (canScheduleExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                return
            }
        } catch (e: SecurityException) {
            // Permission revoked between the check and the call; fall through to inexact.
        }
        am.setWindow(AlarmManager.RTC_WAKEUP, millis, WINDOW_MILLIS, pi)
    }

    private fun pendingIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, AlarmReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private const val WINDOW_MILLIS = 10 * 60 * 1000L
}
