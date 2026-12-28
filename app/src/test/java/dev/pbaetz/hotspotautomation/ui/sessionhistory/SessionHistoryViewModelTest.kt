package dev.pbaetz.hotspotautomation.ui.sessionhistory

import androidx.lifecycle.SavedStateHandle
import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.EndedSession
import dev.pbaetz.hotspotautomation.data.FakeSessionHistoryRepository
import dev.pbaetz.hotspotautomation.data.HotspotOwnership
import dev.pbaetz.hotspotautomation.data.SessionOutcome
import dev.pbaetz.hotspotautomation.data.SessionRecord
import dev.pbaetz.hotspotautomation.data.SwitchFailure
import java.util.UUID
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionHistoryViewModelTest {
    private val history = FakeSessionHistoryRepository(CAR, HEADPHONES)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `at first, all Sessions are shown, the newest first`() = runTest {
        val sessions = record(CAR to TURNED_ON, CAR to ON_FAILED, HEADPHONES to ALREADY_ON)

        assertEquals(sessions.reversed(), state(viewModel()).sessions)
    }

    @Test
    fun `the failed filter shows both failures to turn on and failures to turn off`() = runTest {
        val (_, onFailed, _, offFailed) =
            record(CAR to TURNED_ON, CAR to ON_FAILED, CAR to ALREADY_ON, CAR to OFF_FAILED)
        val viewModel = viewModel()

        viewModel.showFailedOnly(true)

        assertEquals(listOf(offFailed, onFailed), state(viewModel).sessions)
    }

    @Test
    fun `with only one device in the history, there is no Trigger Device to filter by`() = runTest {
        record(CAR to TURNED_ON, CAR to ON_FAILED)

        assertEquals(emptyList<Device>(), state(viewModel()).triggerDevices)
    }

    @Test
    fun `with more than one device in the history, each is offered once, sorted by name`() = runTest {
        record(HEADPHONES to TURNED_ON, CAR to TURNED_ON, HEADPHONES to TURNED_ON)

        assertEquals(listOf(CAR, HEADPHONES), state(viewModel()).triggerDevices)
    }

    @Test
    fun `the devices to filter by do not depend on the failed filter`() = runTest {
        record(CAR to ON_FAILED, HEADPHONES to TURNED_ON)
        val viewModel = viewModel()

        viewModel.showFailedOnly(true)

        assertEquals(listOf(CAR, HEADPHONES), state(viewModel).triggerDevices)
    }

    @Test
    fun `the Trigger Device filter shows only the Sessions of that device, until all are chosen again`() = runTest {
        val sessions = record(CAR to TURNED_ON, HEADPHONES to TURNED_ON)
        val viewModel = viewModel()

        viewModel.showTriggerDevice(CAR)

        assertEquals(CAR, state(viewModel).triggerDevice)
        assertEquals(listOf(sessions[0]), state(viewModel).sessions)
        viewModel.showTriggerDevice(null)
        assertEquals(sessions.reversed(), state(viewModel).sessions)
    }

    @Test
    fun `both filters together show only the failed Sessions of that device`() = runTest {
        val sessions = record(CAR to TURNED_ON, CAR to ON_FAILED, HEADPHONES to OFF_FAILED)
        val viewModel = viewModel()

        viewModel.showFailedOnly(true)
        viewModel.showTriggerDevice(CAR)

        assertEquals(listOf(sessions[1]), state(viewModel).sessions)
    }

    @Test
    fun `filters that no Session matches are told apart from an empty history`() = runTest {
        val viewModel = viewModel()
        assertTrue(state(viewModel).historyEmpty)
        record(CAR to TURNED_ON)

        viewModel.showFailedOnly(true)

        assertEquals(emptyList<EndedSession>(), state(viewModel).sessions)
        assertFalse(state(viewModel).historyEmpty)
    }

    @Test
    fun `the filters survive Android closing the app in the background`() = runTest {
        val sessions = record(CAR to TURNED_ON, CAR to ON_FAILED, HEADPHONES to OFF_FAILED)
        val savedState = SavedStateHandle()
        viewModel(savedState).run {
            showFailedOnly(true)
            showTriggerDevice(CAR)
        }

        assertEquals(listOf(sessions[1]), state(viewModel(savedState)).sessions)
    }

    @Test
    fun `clearing removes all Sessions, whatever the filters show`() = runTest {
        record(CAR to TURNED_ON, CAR to ON_FAILED, HEADPHONES to OFF_FAILED)
        val viewModel = viewModel()
        viewModel.showFailedOnly(true)
        viewModel.showTriggerDevice(CAR)

        viewModel.clear()

        assertEquals(emptyList<EndedSession>(), history.sessions.value)
        assertTrue(state(viewModel).historyEmpty)
    }

    @Test
    fun `clearing resets the filters, so that they do not hide the next Sessions`() = runTest {
        record(CAR to ON_FAILED, HEADPHONES to TURNED_ON)
        val viewModel = viewModel()
        viewModel.showFailedOnly(true)
        viewModel.showTriggerDevice(CAR)

        viewModel.clear()
        val next = record(CAR to TURNED_ON, HEADPHONES to TURNED_ON)

        assertEquals(next.reversed(), state(viewModel).sessions)
    }

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        SessionHistoryViewModel(history, savedState)

    private suspend fun state(viewModel: SessionHistoryViewModel) = viewModel.uiState.filterNotNull().first()

    /** Records one Session per hour, in the given order, and returns them. */
    private suspend fun record(vararg sessions: Pair<Device, SessionOutcome>): List<EndedSession> =
        sessions.mapIndexed { hour, (device, outcome) ->
            EndedSession(UUID.randomUUID(), MORNING + hour.hours, MORNING + hour.hours + 20.minutes, device, outcome)
        }.onEach {
            val session = SessionRecord(
                it.id,
                bootCount = 1,
                it.triggerDevice.address,
                HotspotOwnership.NotOwned,
                disconnectedAt = null,
                it.startedAt,
                it.outcome
            )
            history.record(session, it.endedAt)
        }

    private companion object {
        val MORNING = Instant.parse("2026-12-27T08:00:00Z")
        val CAR = Device("01", "Car")
        val HEADPHONES = Device("02", "Headphones")
        val TURNED_ON = SessionOutcome.TurnedOn
        val ALREADY_ON = SessionOutcome.AlreadyOn
        val ON_FAILED = SessionOutcome.TurningOnFailed(SwitchFailure.TileNotFound)
        val OFF_FAILED = SessionOutcome.TurningOffFailed(SwitchFailure.NoResponse)
    }
}
