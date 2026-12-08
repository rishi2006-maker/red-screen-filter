package app.red.filter

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build

object Notifications {

    private const val CHANNEL_ID = "red_filter"
    const val ID_RUNNING = 1
    private const val ID_PROMPT = 2

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.channel_description)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    /** The ongoing notification required while the overlay service runs. */
    fun filterOn(context: Context): Notification {
        ensureChannel(context)
        val stopIntent = PendingIntent.getService(
            context,
            1,
            Intent(context, OverlayService::class.java).setAction(OverlayService.ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(context, R.drawable.ic_stat_filter),
            context.getString(R.string.notification_turn_off),
            stopIntent,
        ).build()
        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_filter)
            .setContentTitle(context.getString(R.string.notification_on_title))
            .setContentText(context.getString(R.string.notification_on_text))
            .setContentIntent(openApp(context, enable = false))
            .addAction(stopAction)
            .setOngoing(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
    }

    /** Fallback when Android refuses to start the filter from a background schedule alarm. */
    fun showEnablePrompt(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_filter)
            .setContentTitle(context.getString(R.string.notification_prompt_title))
            .setContentText(context.getString(R.string.notification_prompt_text))
            .setContentIntent(openApp(context, enable = true))
            .setAutoCancel(true)
            .build()
        try {
            context.getSystemService(NotificationManager::class.java)?.notify(ID_PROMPT, notification)
        } catch (e: SecurityException) {
            // Notification permission denied; nothing else we can do from the background.
        }
    }

    fun cancelEnablePrompt(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(ID_PROMPT)
    }

    private fun openApp(context: Context, enable: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_ENABLE, enable)
        return PendingIntent.getActivity(
            context,
            if (enable) 3 else 2,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
