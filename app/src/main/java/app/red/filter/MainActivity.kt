package app.red.filter

import android.Manifest
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var prefs: Prefs
    private var uiState by mutableStateOf(UiState())

    /** The user asked to turn the filter on but first had to grant the overlay permission. */
    private var pendingEnable = false

    // Keeps the UI in sync when the service, schedule or notification changes settings.
    private val prefsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refreshSettings() }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
        )
        prefs = Prefs(this)
        pendingEnable = savedInstanceState?.getBoolean(STATE_PENDING_ENABLE) ?: false
        prefs.sp.registerOnSharedPreferenceChangeListener(prefsListener)
        refreshState()
        // Re-arm alarms in case they were lost (force-stop clears them).
        Scheduler.reschedule(this)
        handleIntent(intent)

        setContent {
            RedTheme {
                RedScreen(
                    state = uiState,
                    onToggle = ::toggle,
                    onIntensity = { prefs.intensity = it },
                    onScheduleEnabled = ::setScheduleEnabled,
                    onPickStart = { pickTime(prefs.startMinutes) { m -> prefs.startMinutes = m; onScheduleChanged() } },
                    onPickEnd = { pickTime(prefs.endMinutes) { m -> prefs.endMinutes = m; onScheduleChanged() } },
                    onGrantOverlay = ::openOverlaySettings,
                    onOpenAppInfo = ::openAppInfo,
                    onGrantExactAlarm = ::openExactAlarmSettings,
                    formatTime = ::formatTime,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (pendingEnable && FilterController.canDrawOverlays(this)) {
            pendingEnable = false
            FilterController.turnOn(this)
        } else {
            // Restart the service if it died, or clear "on" if the permission was revoked.
            FilterController.sync(this)
        }
        // Exact-alarm permission may have changed in Settings.
        Scheduler.reschedule(this)
        refreshState()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_PENDING_ENABLE, pendingEnable)
    }

    override fun onDestroy() {
        prefs.sp.unregisterOnSharedPreferenceChangeListener(prefsListener)
        super.onDestroy()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_ENABLE, false) == true) {
            intent.removeExtra(EXTRA_ENABLE)
            Notifications.cancelEnablePrompt(this)
            pendingEnable = true // acted on in onResume, once we are in the foreground
        }
    }

    /** Full refresh, including permissions (which can change while we're in the background). */
    private fun refreshState() {
        uiState = uiState.copy(
            hasOverlayPermission = FilterController.canDrawOverlays(this),
            canScheduleExact = Scheduler.canScheduleExact(this),
        )
        refreshSettings()
    }

    /** Cheap refresh of saved settings only; runs on every slider movement. */
    private fun refreshSettings() {
        uiState = uiState.copy(
            enabled = prefs.enabled,
            intensity = prefs.intensity,
            scheduleEnabled = prefs.scheduleEnabled,
            startMinutes = prefs.startMinutes,
            endMinutes = prefs.endMinutes,
        )
    }

    private fun toggle() {
        if (prefs.enabled) {
            pendingEnable = false
            FilterController.turnOff(this)
        } else if (FilterController.canDrawOverlays(this)) {
            askNotificationPermissionOnce()
            FilterController.turnOn(this)
        } else {
            pendingEnable = true
            openOverlaySettings()
        }
    }

    private fun setScheduleEnabled(enabled: Boolean) {
        prefs.scheduleEnabled = enabled
        onScheduleChanged()
    }

    private fun onScheduleChanged() {
        Scheduler.reschedule(this)
        Scheduler.applyNow(this, fromBackground = false)
        refreshState()
    }

    private fun askNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (prefs.askedNotificationPermission) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) return
        prefs.askedNotificationPermission = true
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun openOverlaySettings() {
        val specific = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        if (!tryStart(specific) && !tryStart(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))) {
            // e.g. Android Go devices, which don't support overlays at all.
            pendingEnable = false
            Toast.makeText(this, R.string.overlay_unsupported, Toast.LENGTH_LONG).show()
        }
    }

    private fun openAppInfo() {
        tryStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        tryStart(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
    }

    private fun tryStart(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }

    private fun pickTime(current: Int, onPicked: (Int) -> Unit) {
        TimePickerDialog(
            this,
            { _, hour, minute -> onPicked(hour * 60 + minute) },
            current / 60,
            current % 60,
            DateFormat.is24HourFormat(this),
        ).show()
    }

    private fun formatTime(minutes: Int): String {
        val pattern = if (DateFormat.is24HourFormat(this)) "HH:mm" else "h:mm a"
        return LocalTime.of(minutes / 60, minutes % 60)
            .format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }

    companion object {
        const val EXTRA_ENABLE = "app.red.filter.extra.ENABLE"
        private const val STATE_PENDING_ENABLE = "pending_enable"
    }
}

data class UiState(
    val enabled: Boolean = false,
    val intensity: Int = Prefs.DEFAULT_INTENSITY,
    val scheduleEnabled: Boolean = false,
    val startMinutes: Int = Prefs.DEFAULT_START,
    val endMinutes: Int = Prefs.DEFAULT_END,
    val hasOverlayPermission: Boolean = true,
    val canScheduleExact: Boolean = true,
)
