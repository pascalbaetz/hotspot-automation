package dev.pbaetz.hotspotautomation.data

import java.time.LocalTime

/** When a Reminder notifies on a day in its Reminder Window. */
sealed interface Moment {
    /** When the Trigger Device connects. */
    data object GettingIn : Moment

    /** When the Trigger Device has stayed disconnected for a while. */
    data object GettingOut : Moment

    /** At about this [time]. */
    data class TimeOfDay(val time: LocalTime) : Moment
}
