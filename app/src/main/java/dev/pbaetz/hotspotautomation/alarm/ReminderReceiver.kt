package dev.pbaetz.hotspotautomation.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.pbaetz.hotspotautomation.di.ApplicationScope
import dev.pbaetz.hotspotautomation.domain.Reminders
import dev.pbaetz.hotspotautomation.handleAsync
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope

/**
 * Tells [Reminders] that the alarm has gone off, that "Done" was tapped in a notification, or that
 * something has happened that changes or drops the alarm. Works while the app is not open.
 */
class ReminderReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun reminders(): Reminders

        @ApplicationScope
        fun scope(): CoroutineScope
    }

    override fun onReceive(context: Context, intent: Intent) {
        val dependencies = EntryPointAccessors.fromApplication<Dependencies>(context)
        val reminders = dependencies.reminders()
        when (intent.action) {
            ACTION_DONE -> {
                val id = intent.getLongExtra(EXTRA_REMINDER_ID, NO_ID)
                val date = LocalDate.parse(intent.getStringExtra(EXTRA_DATE))
                handleAsync(dependencies.scope()) { reminders.markAsDoneFromNotification(id, date) }
            }

            ACTION_ALARM,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            // Can change the first day of the week.
            Intent.ACTION_LOCALE_CHANGED -> handleAsync(dependencies.scope()) { reminders.refresh() }
        }
    }

    companion object {
        const val ACTION_ALARM = "dev.pbaetz.hotspotautomation.REMINDER_ALARM"
        const val ACTION_DONE = "dev.pbaetz.hotspotautomation.REMINDER_DONE"
        const val EXTRA_REMINDER_ID = "reminderId"

        /** The date for which the notification was shown, as ISO 8601 text. */
        const val EXTRA_DATE = "date"

        /** Room's ids begin with 1. */
        private const val NO_ID = 0L
    }
}
