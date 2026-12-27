package dev.pbaetz.hotspotautomation.ui.reminders

import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.FakeDeviceRepository
import dev.pbaetz.hotspotautomation.data.FakeReminderRepository
import dev.pbaetz.hotspotautomation.data.ReminderDetails
import dev.pbaetz.hotspotautomation.domain.FakePhoneCalendar
import dev.pbaetz.hotspotautomation.domain.FakePhoneClock
import dev.pbaetz.hotspotautomation.domain.FakePrerequisites
import dev.pbaetz.hotspotautomation.domain.FakeReminderAlarm
import dev.pbaetz.hotspotautomation.domain.FakeReminderNotifier
import dev.pbaetz.hotspotautomation.domain.PhoneClock
import dev.pbaetz.hotspotautomation.domain.Prerequisite
import dev.pbaetz.hotspotautomation.domain.Reminders
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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
class RemindersViewModelTest {
    private val deviceRepository = FakeDeviceRepository()
    private val prerequisites = FakePrerequisites()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `without a Trigger Device, the page says so until one is chosen`() = runTest {
        val viewModel = viewModel()
        assertEquals(listOf(Prerequisite.TriggerDeviceChosen), viewModel.missing())

        deviceRepository.triggerDevice.value = CAR
        assertEquals(emptyList<Prerequisite>(), viewModel.missing())
    }

    @Test
    fun `a missing Bluetooth permission comes first, and goes after a refresh once it is granted`() = runTest {
        prerequisites.missing += Prerequisite.BluetoothPermission
        val viewModel = viewModel()
        assertEquals(listOf(Prerequisite.BluetoothPermission, Prerequisite.TriggerDeviceChosen), viewModel.missing())

        prerequisites.missing.clear()
        viewModel.refresh()
        assertEquals(listOf(Prerequisite.TriggerDeviceChosen), viewModel.missing())
    }

    @Test
    fun `the accessibility service plays no part`() = runTest {
        prerequisites.missing += Prerequisite.AccessibilityService
        deviceRepository.triggerDevice.value = CAR

        assertEquals(emptyList<Prerequisite>(), viewModel().missing())
    }

    @Test
    fun `a Reminder done in the last Period is open once the user returns to the page`() = runTest {
        val clock = FakePhoneClock(testScheduler)
        val viewModel = viewModel(clock)
        viewModel.add(ReminderDetails.NEW.copy(name = "Charge"))
        val firstVisit = visit(viewModel)
        viewModel.setDone(checkNotNull(viewModel.uiState.value).reminders.single().reminder.id, done = true)
        assertFalse(checkNotNull(viewModel.uiState.value).reminders.single().open)
        firstVisit.cancel()

        clock.sleep(31.days)
        visit(viewModel)

        assertTrue(checkNotNull(viewModel.uiState.value).reminders.single().open)
    }

    private fun TestScope.viewModel(clock: PhoneClock = FakePhoneClock(testScheduler)) = RemindersViewModel(
        Reminders(
            FakeReminderRepository(),
            FakeReminderNotifier { "" },
            FakeReminderAlarm(),
            clock,
            FakePhoneCalendar(),
            deviceRepository,
            backgroundScope
        ),
        deviceRepository,
        prerequisites
    )

    /** Shows the page until the returned job is cancelled. */
    private fun TestScope.visit(viewModel: RemindersViewModel): Job =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

    private suspend fun RemindersViewModel.missing() = uiState.filterNotNull().first().missingPrerequisites

    private companion object {
        val CAR = Device("00:00:00:00:00:01", "Car")
    }
}
