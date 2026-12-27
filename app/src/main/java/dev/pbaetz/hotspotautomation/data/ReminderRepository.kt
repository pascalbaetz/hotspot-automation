package dev.pbaetz.hotspotautomation.data

import kotlinx.coroutines.flow.Flow

/** Stores the Reminders. The rules about them are in [dev.pbaetz.hotspotautomation.domain.Reminders]. */
interface ReminderRepository {
    /** All Reminders, in the order in which they were added. */
    val reminders: Flow<List<Reminder>>

    /** Adds a Reminder that is turned on and was never done, and returns its id. */
    suspend fun add(details: ReminderDetails): Long

    /** Replaces the Reminder with the same id. Does nothing if it has been deleted. */
    suspend fun update(reminder: Reminder)

    suspend fun delete(id: Long)
}
