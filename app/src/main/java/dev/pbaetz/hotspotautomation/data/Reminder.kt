package dev.pbaetz.hotspotautomation.data

import java.time.LocalDate

/**
 * A Reminder as it is stored. Whether it is open depends on the current date, so only
 * [Reminders][dev.pbaetz.hotspotautomation.domain.Reminders] can tell.
 *
 * @property id never used again for another Reminder
 * @property firstPeriodOn a day in the calendar week, month or year with which the first Period begins.
 * The others join on without gaps, in both directions.
 * @property enabled false while the user has turned it off, so that it does not notify
 * @property lastDoneOn null if it was never done
 * @property previouslyDoneOn what [lastDoneOn] was before, to undo marking it as done
 * @property lastNotifiedOn the last day on which it has notified. It does not notify again on that day.
 * @property timePassedOn the day on which its time had already passed when the user last changed it, or
 * null. It does not notify at a set time on that day, but still when the user gets in or out.
 */
data class Reminder(
    val id: Long,
    val details: ReminderDetails,
    val firstPeriodOn: LocalDate,
    val enabled: Boolean = true,
    val lastDoneOn: LocalDate? = null,
    val previouslyDoneOn: LocalDate? = null,
    val lastNotifiedOn: LocalDate? = null,
    val timePassedOn: LocalDate? = null
)
