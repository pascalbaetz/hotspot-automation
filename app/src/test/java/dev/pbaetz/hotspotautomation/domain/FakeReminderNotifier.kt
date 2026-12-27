package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Reminder
import java.time.LocalDate

/** @param localTime the date and time that the phone's clock shows */
class FakeReminderNotifier(private val localTime: () -> String) : ReminderNotifier {
    /** Every notification so far, such as "Charge at 2027-01-25T18:00". */
    val sent = mutableListOf<String>()

    /** The names of the Reminders whose notification has not been dismissed. */
    val visible: Collection<String>
        get() = notifications.values.map(Notification::name)

    /** Whether Android blocks the app's notifications. */
    var blocked = false

    private val notifications = mutableMapOf<Long, Notification>()

    /** The visible notification about the Reminder with this [name]. */
    fun notificationAbout(name: String): Notification = notifications.values.first { it.name == name }

    override fun show(reminder: Reminder, date: LocalDate): Boolean {
        if (blocked) return false
        sent += "${reminder.details.name} at ${localTime()}"
        notifications[reminder.id] = Notification(reminder.details.name, reminder.id, date)
        return true
    }

    override fun dismiss(id: Long) {
        notifications -= id
    }

    /** With what its "Done" action passes on. */
    data class Notification(val name: String, val reminderId: Long, val date: LocalDate)
}
