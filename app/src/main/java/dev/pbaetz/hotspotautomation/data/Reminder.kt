package dev.pbaetz.hotspotautomation.data

import java.time.LocalDate

/**
 * A Reminder as it is stored. Whether it is open depends on the current date, so only
 * [Reminders][dev.pbaetz.hotspotautomation.domain.Reminders] can tell.
 *
 * @property id never used again for another Reminder
 * @property lastDoneOn null if it was never done
 * @property previouslyDoneOn what [lastDoneOn] was before, to undo marking it as done
 */
data class Reminder(
    val id: Long,
    val name: String,
    val period: Period,
    val lastDoneOn: LocalDate? = null,
    val previouslyDoneOn: LocalDate? = null
)
