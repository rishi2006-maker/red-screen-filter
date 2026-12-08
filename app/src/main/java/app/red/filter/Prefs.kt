package app.red.filter

import android.content.Context
import android.content.SharedPreferences

/** All persisted settings. A handful of values doesn't justify a database. */
class Prefs(context: Context) {

    val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Whether the user (or the schedule) wants the filter on. */
    var enabled: Boolean
        get() = sp.getBoolean(KEY_ENABLED, false)
        set(value) = sp.edit().putBoolean(KEY_ENABLED, value).apply()

    /** Filter intensity, 0–100. */
    var intensity: Int
        get() = sp.getInt(KEY_INTENSITY, DEFAULT_INTENSITY).coerceIn(0, 100)
        set(value) = sp.edit().putInt(KEY_INTENSITY, value.coerceIn(0, 100)).apply()

    var scheduleEnabled: Boolean
        get() = sp.getBoolean(KEY_SCHEDULE_ENABLED, false)
        set(value) = sp.edit().putBoolean(KEY_SCHEDULE_ENABLED, value).apply()

    /** Activation time, in minutes after midnight. */
    var startMinutes: Int
        get() = sp.getInt(KEY_START, DEFAULT_START).coerceIn(0, ScheduleMath.MINUTES_PER_DAY - 1)
        set(value) = sp.edit().putInt(KEY_START, value).apply()

    /** Deactivation time, in minutes after midnight. */
    var endMinutes: Int
        get() = sp.getInt(KEY_END, DEFAULT_END).coerceIn(0, ScheduleMath.MINUTES_PER_DAY - 1)
        set(value) = sp.edit().putInt(KEY_END, value).apply()

    var askedNotificationPermission: Boolean
        get() = sp.getBoolean(KEY_ASKED_NOTIFICATIONS, false)
        set(value) = sp.edit().putBoolean(KEY_ASKED_NOTIFICATIONS, value).apply()

    companion object {
        private const val FILE = "red_settings"
        const val KEY_ENABLED = "enabled"
        const val KEY_INTENSITY = "intensity"
        const val KEY_SCHEDULE_ENABLED = "schedule_enabled"
        const val KEY_START = "schedule_start"
        const val KEY_END = "schedule_end"
        private const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"

        const val DEFAULT_INTENSITY = 50
        const val DEFAULT_START = 21 * 60 // 21:00
        const val DEFAULT_END = 7 * 60    // 07:00
    }
}
