package dev.pbaetz.hotspotautomation.data

import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/** The Session History. */
interface SessionHistoryRepository {
    /** All ended Sessions, the newest first. */
    val sessions: Flow<List<EndedSession>>

    /** The newest of the [sessions], or null if there is none. */
    val lastSession: Flow<EndedSession?>

    /**
     * Adds an ended Session. The device must have been chosen as the Trigger Device before. If the
     * Session with this start is there already, it stays as it is.
     */
    suspend fun record(startedAt: Instant, endedAt: Instant, triggerDeviceAddress: String, outcome: SessionOutcome)

    /** Changes the outcome of the Session that started at [startedAt], if it has been recorded. */
    suspend fun changeOutcome(startedAt: Instant, outcome: SessionOutcome)

    /** Removes all entries. The devices stay remembered as Trigger Devices. */
    suspend fun clear()
}
