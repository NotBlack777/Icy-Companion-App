package dev.hub.app.install

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.hub.app.R

/**
 * Posts one notification when a newer Hub release exists. The notification opens the release page
 * in the browser; it never starts an install itself.
 */
class AppUpdateNotifier(private val context: Context) {

    fun notify(update: AppUpdate): Boolean {
        if (!canPostNotifications()) return false
        val manager = NotificationManagerCompat.from(context)
        val created = runCatching {
            manager.createNotificationChannel(
                NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                    .setName("Hub updates")
                    .setDescription("A newer version of Hub is available")
                    .build(),
            )
        }.isSuccess
        if (!created || !canPostNotifications()) return false
        if (Build.VERSION.SDK_INT >= 26 && manager.getNotificationChannel(CHANNEL_ID) == null) return false
        val open = Intent(Intent.ACTION_VIEW, Uri.parse(update.releaseUrl))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            context,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle("Hub ${update.version} is available")
            .setContentText("Tap to open the release page and download the update.")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        // A blocked or disabled channel must not crash a background startup check.
        return runCatching { manager.notify(NOTIFICATION_ID, notification) }.isSuccess
    }

    /**
     * Posts a notification for [update] and returns true only when submission succeeded.
     * The caller can use the return value to record that this version was announced.
     */
    fun notifyAndReportPost(update: AppUpdate): Boolean = notify(update)

    /** Whether app, channel and runtime permission allow notification submission. */
    fun canPostNotifications(): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 26 &&
            manager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManagerCompat.IMPORTANCE_NONE
        ) return false
        return Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        const val CHANNEL_ID = "hub-updates"
        private const val NOTIFICATION_ID = 4101
    }
}
