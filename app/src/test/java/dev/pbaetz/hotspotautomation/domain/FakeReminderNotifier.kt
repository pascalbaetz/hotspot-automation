package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Reminder

/** @param localTime the date and time that the phone's clock shows */
class FakeReminderNotifier(private val localTime: () -> String) : ReminderNotifier {
    /** Every notification so far, such as "Charge at 2027-01-25T18:00". */
    val sent = mutableListOf<String>()

    /** The names of the Reminders whose notification has not been dismissed. */
    val visible: Collection<String>
        get() = namesById.values

    /** Whether Android blocks the app's notifications. */
    var blocked = false

    private val namesById = mutableMapOf<Long, String>()

    override fun show(reminder: Reminder): Boolean {
        if (blocked) return false
        sent += "${reminder.details.name} at ${localTime()}"
        namesById[reminder.id] = reminder.details.name
        return true
    }

    override fun dismiss(id: Long) {
        namesById -= id
    }
}
