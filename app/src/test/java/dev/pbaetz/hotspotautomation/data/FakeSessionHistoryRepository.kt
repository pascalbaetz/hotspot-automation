package dev.pbaetz.hotspotautomation.data

import java.util.UUID
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.yield

/** Like the real one, it only takes Sessions of [knownDevices], the ones chosen at some point. */
class FakeSessionHistoryRepository(private vararg val knownDevices: Device) : SessionHistoryRepository {
    override val sessions = MutableStateFlow<List<EndedSession>>(emptyList())
    override val lastSession = sessions.map { it.firstOrNull() }

    override suspend fun record(session: SessionRecord, endedAt: Instant) {
        // Like Room, it suspends, which fails in a cancelled coroutine.
        yield()
        if (sessions.value.any { it.id == session.id }) return
        val device = knownDevices.first { it.address == session.triggerDeviceAddress }
        sessions.value =
            (sessions.value + EndedSession(session.id, session.startedAt, endedAt, device, session.outcome))
                .sortedByDescending(EndedSession::startedAt)
    }

    override suspend fun changeOutcome(id: UUID, outcome: SessionOutcome) {
        yield()
        sessions.value = sessions.value.map { if (it.id == id) it.copy(outcome = outcome) else it }
    }

    override suspend fun clear() {
        yield()
        sessions.value = emptyList()
    }
}
