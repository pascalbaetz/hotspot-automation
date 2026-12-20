package dev.pbaetz.hotspotautomation.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.MainActivity
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.domain.Notifier
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shows short, silent notifications. Without the notification permission it shows nothing, and the
 * Automation carries on regardless.
 */
@Singleton
class AndroidNotifier @Inject constructor(@param:ApplicationContext private val context: Context) : Notifier {
    private val manager = NotificationManagerCompat.from(context)

    override fun hotspotTurnedOn() = show(R.drawable.ic_notification_hotspot_on, R.string.notification_hotspot_on)

    override fun hotspotTurnedOff() = show(R.drawable.ic_notification_hotspot_off, R.string.notification_hotspot_off)

    private fun show(@DrawableRes icon: Int, @StringRes title: Int) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return
        // Created every time, so that the channel's name follows the app language. Low importance
        // would be silent too, but Android then keeps the icon out of the status bar.
        manager.createNotificationChannel(
            NotificationChannel(
                HOTSPOT_CHANNEL,
                context.getString(R.string.notification_channel_hotspot),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                setSound(null, null)
                enableVibration(false)
            }
        )
        manager.deleteNotificationChannel(LOW_IMPORTANCE_HOTSPOT_CHANNEL)
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, HOTSPOT_CHANNEL)
            .setSmallIcon(icon)
            .setContentTitle(context.getString(title))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setSilent(true)
            .build()
        // One ID for both, so that turning off replaces the notification about turning on.
        manager.notify(HOTSPOT_NOTIFICATION_ID, notification)
    }

    private companion object {
        const val HOTSPOT_CHANNEL = "hotspot_switched"

        /** Replaced by [HOTSPOT_CHANNEL], because a channel's importance cannot be changed. */
        const val LOW_IMPORTANCE_HOTSPOT_CHANNEL = "hotspot"
        const val HOTSPOT_NOTIFICATION_ID = 1
    }
}
