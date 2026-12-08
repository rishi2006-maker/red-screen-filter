package app.red.filter

import android.app.AppOpsManager
import android.app.Service
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Foreground service that owns the full-screen red overlay window.
 *
 * The overlay is a single solid-colour view whose *window* alpha encodes the intensity.
 * It is FLAG_NOT_TOUCHABLE and FLAG_NOT_FOCUSABLE, so every touch and key press goes to the
 * app underneath. Window alpha is capped below 0.8 because Android 12+ blocks touches that
 * pass through more opaque overlays from other apps.
 */
class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: Prefs
    private val handler = Handler(Looper.getMainLooper())

    private var overlay: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var watchingPermission = false

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            Prefs.KEY_INTENSITY -> updateAlpha()
            Prefs.KEY_ENABLED -> if (!prefs.enabled) stopSelf()
        }
    }

    // Fires when the user revokes "Display over other apps" while the filter is on.
    private val permissionCheck = Runnable {
        if (!FilterController.canDrawOverlays(this)) {
            prefs.enabled = false
            stopSelf()
        }
    }
    private val opListener = AppOpsManager.OnOpChangedListener { _, pkg ->
        if (pkg == packageName) {
            handler.removeCallbacks(permissionCheck)
            handler.postDelayed(permissionCheck, 300)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = Prefs(this)
        Notifications.ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            prefs.enabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        // Must happen promptly after startForegroundService().
        if (!goForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!prefs.enabled) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!FilterController.canDrawOverlays(this) || !showOverlay()) {
            prefs.enabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        // If the system kills us under memory pressure, come back and restore the filter.
        return START_STICKY
    }

    private fun goForeground(): Boolean = try {
        val notification = Notifications.filterOn(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                Notifications.ID_RUNNING,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(Notifications.ID_RUNNING, notification)
        }
        true
    } catch (e: Exception) {
        false
    }

    private fun showOverlay(): Boolean {
        if (overlay != null) {
            updateAlpha()
            return true
        }
        val view = View(this).apply {
            setBackgroundColor(OVERLAY_COLOR)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        @Suppress("DEPRECATION")
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "RED filter"
            alpha = FilterController.alphaFor(prefs.intensity)
        }
        // The field only exists on Android 9+; touching it on 8.x would crash.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        sizeToScreen(lp)
        return try {
            windowManager.addView(view, lp)
            overlay = view
            params = lp
            prefs.sp.registerOnSharedPreferenceChangeListener(prefsListener)
            startWatchingPermission()
            true
        } catch (e: Exception) {
            // Permission revoked between the check and addView, or overlays unsupported.
            false
        }
    }

    /** Cover the whole display, including the system bar areas where the OS allows it. */
    private fun sizeToScreen(lp: WindowManager.LayoutParams) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lp.width = WindowManager.LayoutParams.MATCH_PARENT
            lp.height = WindowManager.LayoutParams.MATCH_PARENT
            lp.fitInsetsTypes = 0
        } else {
            val size = Point()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealSize(size)
            lp.width = size.x
            lp.height = size.y
        }
    }

    private fun updateAlpha() {
        val view = overlay ?: return
        val lp = params ?: return
        lp.alpha = FilterController.alphaFor(prefs.intensity)
        updateLayout(view, lp)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val view = overlay ?: return
        val lp = params ?: return
        sizeToScreen(lp) // rotation / fold changes on older Android versions
        updateLayout(view, lp)
    }

    private fun updateLayout(view: View, lp: WindowManager.LayoutParams) {
        try {
            windowManager.updateViewLayout(view, lp)
        } catch (e: Exception) {
            // The window is gone (e.g. permission revoked); the permission watcher stops us.
        }
    }

    private fun startWatchingPermission() {
        if (watchingPermission) return
        val ops = getSystemService(AppOpsManager::class.java) ?: return
        try {
            ops.startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, packageName, opListener)
            watchingPermission = true
        } catch (e: Exception) {
            // Not critical: sync() on next app launch also handles revocation.
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        prefs.sp.unregisterOnSharedPreferenceChangeListener(prefsListener)
        if (watchingPermission) {
            try {
                getSystemService(AppOpsManager::class.java)?.stopWatchingMode(opListener)
            } catch (e: Exception) {
                // ignore
            }
            watchingPermission = false
        }
        overlay?.let { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (e: Exception) {
                // Already removed by the system.
            }
        }
        overlay = null
        params = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "app.red.filter.action.STOP"

        /** Deep red. Intensity is applied through window alpha. */
        private val OVERLAY_COLOR = Color.rgb(192, 0, 0)
    }
}
