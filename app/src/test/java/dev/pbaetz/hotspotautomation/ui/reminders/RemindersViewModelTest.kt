package dev.pbaetz.hotspotautomation.ui.reminders

import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.FakeDeviceRepository
import dev.pbaetz.hotspotautomation.data.FakeReminderRepository
import dev.pbaetz.hotspotautomation.domain.FakePhoneCalendar
import dev.pbaetz.hotspotautomation.domain.FakePhoneClock
import dev.pbaetz.hotspotautomation.domain.FakePrerequisites
import dev.pbaetz.hotspotautomation.domain.FakeReminderAlarm
import dev.pbaetz.hotspotautomation.domain.FakeReminderNotifier
import dev.pbaetz.hotspotautomation.domain.Prerequisite
import dev.pbaetz.hotspotautomation.domain.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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

    private fun TestScope.viewModel() = RemindersViewModel(
        Reminders(
            FakeReminderRepository(),
            FakeReminderNotifier { "" },
            FakeReminderAlarm(),
            FakePhoneClock(testScheduler),
            FakePhoneCalendar(),
            deviceRepository,
            backgroundScope
        ),
        deviceRepository,
        prerequisites
    )

    private suspend fun RemindersViewModel.missing() = uiState.filterNotNull().first().missingPrerequisites

    private companion object {
        val CAR = Device("00:00:00:00:00:01", "Car")
    }
}
