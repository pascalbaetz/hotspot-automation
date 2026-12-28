package dev.pbaetz.hotspotautomation.data

import java.util.UUID
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/** The Session History. */
interface SessionHistoryRepository {
    /** All ended Sessions, the newest first. */
    val sessions: Flow<List<EndedSession>>

    /** The newest of the [sessions], or null if there is none. */
    val lastSession: Flow<EndedSession?>

    /**
     * Adds [session], which has ended at [endedAt]. Its device must have been chosen as the Trigger
     * Device before. If the Session is there already, its entry stays as it is.
     */
    suspend fun record(session: SessionRecord, endedAt: Instant)

    /** Changes the outcome of the Session with this [id], if it has been recorded. */
    suspend fun changeOutcome(id: UUID, outcome: SessionOutcome)

    /** Removes all entries. The devices stay remembered as Trigger Devices. */
    suspend fun clear()
}
