package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Reminder
import java.time.LocalDate

/** Shows one notification per Reminder. [Reminders] decides when. */
interface ReminderNotifier {
    /**
     * Shows the notification for [date], which its "Done" action has to pass on to
     * [Reminders.markAsDoneFromNotification]. Returns false if Android blocks it.
     */
    fun show(reminder: Reminder, date: LocalDate): Boolean

    /** Does nothing if the Reminder with this [id] has no notification. */
    fun dismiss(id: Long)
}
