package dev.pbaetz.hotspotautomation.notification

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.MainActivity
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.alarm.ReminderReceiver
import dev.pbaetz.hotspotautomation.data.PeriodUnit
import dev.pbaetz.hotspotautomation.data.Reminder
import dev.pbaetz.hotspotautomation.domain.ReminderNotifier
import java.time.LocalDate
import javax.inject.Inject

/** Shows notifications with sound in a channel of their own, whatever is set for the hotspot notifications. */
class AndroidReminderNotifier @Inject constructor(@param:ApplicationContext private val context: Context) :
    ReminderNotifier {
    private val manager = NotificationManagerCompat.from(context)

    // Lint does not know that areNotificationsEnabled covers the permission.
    @SuppressLint("MissingPermission")
    override fun show(reminder: Reminder, date: LocalDate): Boolean {
        if (!manager.areNotificationsEnabled() || manager.isChannelBlocked(CHANNEL)) return false
        // Created every time, so that the channel's name follows the app language. Default importance
        // plays the sound, but does not cover what the user is doing.
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.notification_channel_reminders),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        val period = reminder.details.period
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(reminder.details.name)
            .setContentText(context.resources.getQuantityString(period.unit.stillToBeDone, period.count, period.count))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openReminders())
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.notification_reminder_done), markAsDone(reminder.id, date))
            .build()
        manager.notify(tag(reminder.id), NOTIFICATION_ID, notification)
        return true
    }

    override fun dismiss(id: Long) = manager.cancel(tag(id), NOTIFICATION_ID)

    private fun openReminders() = PendingIntent.getActivity(
        context,
        0,
        MainActivity.remindersIntent(context),
        PendingIntent.FLAG_IMMUTABLE
    )

    private fun markAsDone(id: Long, date: LocalDate) = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_DONE)
            // Android ignores extras when it compares intents, so this is what tells the notifications
            // apart. Without the date, a later one would get the extras of an earlier one.
            .setIdentifier("${tag(id)}-$date")
            .putExtra(ReminderReceiver.EXTRA_REMINDER_ID, id)
            .putExtra(ReminderReceiver.EXTRA_DATE, date.toString()),
        PendingIntent.FLAG_IMMUTABLE
    )

    /** One notification per Reminder: they share the id and differ in the tag. */
    private fun tag(id: Long) = "reminder-$id"

    private val PeriodUnit.stillToBeDone: Int
        get() = when (this) {
            PeriodUnit.Week -> R.plurals.notification_reminder_weeks
            PeriodUnit.Month -> R.plurals.notification_reminder_months
            PeriodUnit.Year -> R.plurals.notification_reminder_years
        }

    companion object {
        const val CHANNEL = "reminders"

        /** Different from the ids that [AndroidNotifier] uses. */
        private const val NOTIFICATION_ID = 3
    }
}

/** Whether the user has turned the [channel] off, which is only possible once it has been created. */
fun NotificationManagerCompat.isChannelBlocked(channel: String): Boolean =
    getNotificationChannelCompat(channel)?.importance == NotificationManager.IMPORTANCE_NONE
