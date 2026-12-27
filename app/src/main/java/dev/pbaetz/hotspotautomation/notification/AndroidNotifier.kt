package dev.pbaetz.hotspotautomation.notification

import android.Manifest
import android.app.Notification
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
import dev.pbaetz.hotspotautomation.data.SwitchFailure
import dev.pbaetz.hotspotautomation.domain.Notifier
import dev.pbaetz.hotspotautomation.domain.Prerequisite
import dev.pbaetz.hotspotautomation.ui.start.explanation
import dev.pbaetz.hotspotautomation.ui.start.shortName
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shows short, silent notifications about the hotspot, and noticeable ones, with sound and vibration,
 * about failures. Without the notification permission it shows nothing, and the Automation carries on
 * regardless.
 */
@Singleton
class AndroidNotifier @Inject constructor(@param:ApplicationContext private val context: Context) : Notifier {
    private val manager = NotificationManagerCompat.from(context)

    override fun hotspotTurnedOn() =
        showHotspot(R.drawable.ic_notification_hotspot_on, R.string.notification_hotspot_on)

    override fun hotspotTurnedOff() =
        showHotspot(R.drawable.ic_notification_hotspot_off, R.string.notification_hotspot_off)

    override fun turningOnFailed(reason: SwitchFailure) = showFailure(
        R.string.notification_turning_on_failed,
        withReason(reason, R.string.notification_turning_on_failed_text)
    )

    override fun turningOffFailed(reason: SwitchFailure) = showFailure(
        R.string.notification_turning_off_failed,
        withReason(reason, R.string.notification_turning_off_failed_text)
    )

    override fun prerequisitesMissing(missing: Set<Prerequisite>) = showFailure(
        R.string.notification_prerequisites_missing,
        context.getString(
            R.string.notification_prerequisites_missing_text,
            missing.joinToString { context.getString(it.shortName) }
        )
    )

    // Needs no permission. Should the user have removed the notification already, it does nothing.
    override fun dismissFailure() = manager.cancel(FAILURE_NOTIFICATION_ID)

    /** Puts the reason first, because it tells the user what to fix. */
    private fun withReason(reason: SwitchFailure, @StringRes text: Int) =
        context.getString(reason.explanation) + " " + context.getString(text)

    private fun showHotspot(@DrawableRes icon: Int, @StringRes title: Int) {
        // Created every time, so that the channel's name follows the app language. Low importance on
        // purpose: these go to the silent notifications, and Android keeps them out of the status bar.
        manager.createNotificationChannel(
            NotificationChannel(
                HOTSPOT_CHANNEL,
                context.getString(R.string.notification_channel_hotspot),
                NotificationManager.IMPORTANCE_LOW
            )
        )
        val notification = builder(HOTSPOT_CHANNEL, icon, title)
            .setSilent(true)
            .build()
        // One ID for both, so that turning off replaces the notification about turning on.
        post(HOTSPOT_NOTIFICATION_ID, notification)
    }

    private fun showFailure(@StringRes title: Int, text: String) {
        // High importance, so that it pops up, plays the default sound and vibrates, as far as the
        // phone's sound mode allows. Android fixes a channel's sound and vibration once it exists, so
        // creating it again only updates the name.
        manager.createNotificationChannel(
            NotificationChannel(
                FAILURE_CHANNEL,
                context.getString(R.string.notification_channel_failure),
                NotificationManager.IMPORTANCE_HIGH
            ).apply { enableVibration(true) }
        )
        val notification = builder(FAILURE_CHANNEL, R.drawable.ic_notification_hotspot_error, title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .build()
        // Its own ID, so that a later notification about the hotspot does not replace the failure.
        post(FAILURE_NOTIFICATION_ID, notification)
    }

    private fun post(id: Int, notification: Notification) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) manager.notify(id, notification)
    }

    /** Opens the app when tapped, and goes away then. */
    private fun builder(channel: String, @DrawableRes icon: Int, @StringRes title: Int) =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(icon)
            .setContentTitle(context.getString(title))
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setAutoCancel(true)

    private companion object {
        const val HOTSPOT_CHANNEL = "hotspot"
        const val FAILURE_CHANNEL = "failure"
        const val HOTSPOT_NOTIFICATION_ID = 1
        const val FAILURE_NOTIFICATION_ID = 2
    }
}
