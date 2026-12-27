package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Reminder

/** Shows one notification per Reminder. [Reminders] decides when. */
interface ReminderNotifier {
    /** Returns false if Android blocks the notification. */
    fun show(reminder: Reminder): Boolean

    /** Does nothing if the Reminder with this [id] has no notification. */
    fun dismiss(id: Long)
}
