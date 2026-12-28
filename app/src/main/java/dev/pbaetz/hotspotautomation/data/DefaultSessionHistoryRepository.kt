package dev.pbaetz.hotspotautomation.data

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Singleton
class DefaultSessionHistoryRepository @Inject constructor(database: AppDatabase) : SessionHistoryRepository {
    private val dao = database.sessionDao()

    override val sessions: Flow<List<EndedSession>> = newest(ALL)

    override val lastSession: Flow<EndedSession?> = newest(1).map { it.firstOrNull() }

    override suspend fun record(session: SessionRecord, endedAt: Instant) = dao.insertUnlessPresent(
        SessionEntity(
            id = session.id,
            startedAtMillis = session.startedAt.toEpochMilliseconds(),
            endedAtMillis = endedAt.toEpochMilliseconds(),
            triggerDeviceAddress = session.triggerDeviceAddress,
            outcome = session.outcome.stored,
            failureReason = session.outcome.failureReason
        )
    )

    override suspend fun changeOutcome(id: UUID, outcome: SessionOutcome) =
        dao.updateOutcome(id, outcome.stored, outcome.failureReason)

    override suspend fun clear() = dao.deleteAll()

    /** Room also reports changes to other rows of the tables, so equal results are left out. */
    private fun newest(limit: Int) = dao.newest(limit)
        .map { rows -> rows.map(SessionWithDeviceName::toEndedSession) }
        .distinctUntilChanged()

    private companion object {
        const val ALL = -1
    }
}

private fun SessionWithDeviceName.toEndedSession() = EndedSession(
    id = session.id,
    startedAt = Instant.fromEpochMilliseconds(session.startedAtMillis),
    endedAt = Instant.fromEpochMilliseconds(session.endedAtMillis),
    triggerDevice = Device(session.triggerDeviceAddress, triggerDeviceName),
    outcome = session.outcome.withReason(session.failureReason)
)
