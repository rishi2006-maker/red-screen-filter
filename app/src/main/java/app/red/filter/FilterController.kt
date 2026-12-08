package app.red.filter

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings

/** The single entry point for turning the overlay on and off. */
object FilterController {

    /** Highest window alpha. Android 12+ blocks touches through overlays above 0.8. */
    const val MAX_ALPHA = 0.79f

    fun alphaFor(intensity: Int): Float = intensity.coerceIn(0, 100) / 100f * MAX_ALPHA

    fun canDrawOverlays(context: Context): Boolean {
        if (Settings.canDrawOverlays(context)) return true
        // Android 8.0 can report a stale "false" right after the user grants the permission.
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.O) {
            val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
            @Suppress("DEPRECATION")
            val mode = ops.checkOpNoThrow(
                AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW,
                Process.myUid(),
                context.packageName,
            )
            return mode == AppOpsManager.MODE_ALLOWED
        }
        return false
    }

    /**
     * Turns the filter on.
     * @param fromBackground true when called from an alarm or boot receiver. If Android refuses
     * to start the service from the background, a "tap to turn on" notification is shown instead.
     * @return true if the overlay service was started.
     */
    fun turnOn(context: Context, fromBackground: Boolean = false): Boolean {
        val app = context.applicationContext
        val prefs = Prefs(app)
        if (!canDrawOverlays(app)) {
            prefs.enabled = false
            if (fromBackground) Notifications.showEnablePrompt(app)
            return false
        }
        prefs.enabled = true
        return try {
            app.startForegroundService(Intent(app, OverlayService::class.java))
            Notifications.cancelEnablePrompt(app)
            true
        } catch (e: Exception) {
            // e.g. ForegroundServiceStartNotAllowedException on Android 12+.
            prefs.enabled = false
            if (fromBackground) Notifications.showEnablePrompt(app)
            false
        }
    }

    fun turnOff(context: Context) {
        val app = context.applicationContext
        Prefs(app).enabled = false
        Notifications.cancelEnablePrompt(app)
        app.stopService(Intent(app, OverlayService::class.java))
    }

    /**
     * Makes reality match the saved state, e.g. after the process was killed or the
     * permission was revoked while the app was closed. Call only from the foreground.
     */
    fun sync(context: Context) {
        val prefs = Prefs(context)
        if (prefs.enabled) turnOn(context) else turnOff(context)
    }
}
