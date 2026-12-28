package dev.pbaetz.hotspotautomation.domain

import kotlin.time.Instant

/**
 * Has [Reminders.refresh] called at a later time, even if the app is not running then. Android forgets
 * it when the phone restarts and when the app is updated.
 */
interface ReminderAlarm {
    /** Replaces the time set before. The call comes at about [time], but never earlier. */
    fun setFor(time: Instant)

    fun cancel()
}
