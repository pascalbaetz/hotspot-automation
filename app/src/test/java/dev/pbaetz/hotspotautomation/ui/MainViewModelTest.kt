package dev.pbaetz.hotspotautomation.ui

import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.FakeDeviceRepository
import dev.pbaetz.hotspotautomation.data.FakeHintRepository
import dev.pbaetz.hotspotautomation.data.PairedDevices
import dev.pbaetz.hotspotautomation.domain.FakeDeviceConnections
import dev.pbaetz.hotspotautomation.domain.FakeHotspotController
import dev.pbaetz.hotspotautomation.domain.FakeNotifier
import dev.pbaetz.hotspotautomation.domain.FakePhoneClock
import dev.pbaetz.hotspotautomation.domain.FakePrerequisites
import dev.pbaetz.hotspotautomation.domain.HotspotAutomation
import dev.pbaetz.hotspotautomation.domain.HotspotTest
import dev.pbaetz.hotspotautomation.domain.Prerequisite
import dev.pbaetz.hotspotautomation.language.AppLanguage
import dev.pbaetz.hotspotautomation.language.AppLanguageSetting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val repository = FakeDeviceRepository()
    private val languageSetting = FakeAppLanguageSetting()
    private val hints = FakeHintRepository()
    private val prerequisites = FakePrerequisites()
    private val hotspot = FakeHotspotController()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a Trigger Device renamed since it was chosen is shown with its current name`() = runTest {
        repository.triggerDevice.value = Device("01", "Car")
        repository.pairedDevices.value =
            PairedDevices.Available(listOf(Device("02", "Headphones"), Device("01", "New car")))

        assertEquals("New car", shownTriggerDeviceName())
    }

    @Test
    fun `the Trigger Device keeps its stored name while Bluetooth is off`() = runTest {
        repository.triggerDevice.value = Device("01", "Car")
        repository.pairedDevices.value = PairedDevices.BluetoothOff

        assertEquals("Car", shownTriggerDeviceName())
    }

    @Test
    fun `a Trigger Device that is no longer paired is still shown`() = runTest {
        repository.triggerDevice.value = Device("01", "Car")
        repository.pairedDevices.value = PairedDevices.Available(listOf(Device("02", "Headphones")))

        assertEquals("Car", shownTriggerDeviceName())
    }

    @Test
    fun `the app language is shown`() = runTest {
        languageSetting.language = AppLanguage.German

        assertEquals(AppLanguage.German, shownLanguage(viewModel()))
    }

    @Test
    fun `choosing a language makes it the app language`() = runTest {
        val viewModel = viewModel()

        viewModel.chooseLanguage(AppLanguage.English)

        assertEquals(AppLanguage.English, languageSetting.language)
        assertEquals(AppLanguage.English, shownLanguage(viewModel))
    }

    @Test
    fun `a language changed in Android's settings is shown after a refresh`() = runTest {
        val viewModel = viewModel()
        shownLanguage(viewModel)

        languageSetting.language = AppLanguage.German
        viewModel.refresh()

        assertEquals(AppLanguage.German, shownLanguage(viewModel))
    }

    @Test
    fun `the hint about Android's automatic turn-off is shown at first`() = runTest {
        assertTrue(autoTurnOffHintShown(viewModel()))
    }

    @Test
    fun `a dismissed hint about Android's automatic turn-off does not come back`() = runTest {
        viewModel().dismissAutoTurnOffHint()

        assertFalse(autoTurnOffHintShown(viewModel()))
    }

    @Test
    fun `with everything in place, the Automation is ready`() = runTest {
        everythingInPlace()

        val state = state(viewModel())

        assertEquals(ShownStatus.Ready, state.status)
        assertEquals(emptyList<Prerequisite>(), state.missingPrerequisites)
    }

    @Test
    fun `a missing prerequisite of the phone blocks the Automation and is listed`() = runTest {
        everythingInPlace()
        prerequisites.missing += Prerequisite.BluetoothPermission

        val state = state(viewModel())

        assertEquals(ShownStatus.Blocked, state.status)
        assertEquals(listOf(Prerequisite.BluetoothPermission), state.missingPrerequisites)
    }

    @Test
    fun `without a Trigger Device, the Automation is blocked`() = runTest {
        everythingInPlace()
        repository.triggerDevice.value = null

        val state = state(viewModel())

        assertEquals(ShownStatus.Blocked, state.status)
        assertEquals(listOf(Prerequisite.TriggerDeviceChosen), state.missingPrerequisites)
    }

    @Test
    fun `a Trigger Device that is no longer paired is reported`() = runTest {
        everythingInPlace()
        repository.pairedDevices.value = PairedDevices.Available(listOf(Device("02", "Headphones")))

        assertEquals(listOf(Prerequisite.TriggerDevicePaired), state(viewModel()).missingPrerequisites)
    }

    @Test
    fun `while Bluetooth is off, the Trigger Device is not reported as unpaired`() = runTest {
        everythingInPlace()
        repository.pairedDevices.value = PairedDevices.BluetoothOff

        assertEquals(ShownStatus.Ready, state(viewModel()).status)
    }

    @Test
    fun `all missing prerequisites are listed in a fixed order`() = runTest {
        repository.triggerDevice.value = null
        prerequisites.missing += setOf(Prerequisite.BluetoothPermission, Prerequisite.AccessibilityService)

        assertEquals(
            listOf(
                Prerequisite.AccessibilityService,
                Prerequisite.BluetoothPermission,
                Prerequisite.TriggerDeviceChosen
            ),
            state(viewModel()).missingPrerequisites
        )
    }

    @Test
    fun `a paused Automation shows as paused, and still lists what is missing`() = runTest {
        everythingInPlace()
        repository.automationEnabled.value = false
        prerequisites.missing += Prerequisite.AccessibilityService

        val state = state(viewModel())

        assertEquals(ShownStatus.Paused, state.status)
        assertEquals(listOf(Prerequisite.AccessibilityService), state.missingPrerequisites)
    }

    @Test
    fun `a running Session shows as such`() = runTest {
        everythingInPlace()
        val viewModel = viewModel()

        automation.onDeviceConnected(CAR.address)

        assertEquals(ShownStatus.InSession, state(viewModel).status)
    }

    @Test
    fun `a prerequisite fixed in Android's settings is no longer shown after a refresh`() = runTest {
        everythingInPlace()
        prerequisites.missing += Prerequisite.AccessibilityService
        val viewModel = viewModel()
        state(viewModel)

        prerequisites.missing.clear()
        viewModel.refresh()

        assertEquals(ShownStatus.Ready, state(viewModel).status)
    }

    @Test
    fun `the test is available with everything in place`() = runTest {
        everythingInPlace()

        assertEquals(TestAvailability.Available, state(viewModel()).testAvailability)
    }

    @Test
    fun `the test is unavailable during a Session`() = runTest {
        everythingInPlace()
        val viewModel = viewModel()

        automation.onDeviceConnected(CAR.address)

        assertEquals(TestAvailability.DuringSession, state(viewModel).testAvailability)
    }

    @Test
    fun `the test is unavailable while a prerequisite of the phone is missing`() = runTest {
        everythingInPlace()
        prerequisites.missing += Prerequisite.AccessibilityService

        assertEquals(TestAvailability.PrerequisiteMissing, state(viewModel()).testAvailability)
    }

    @Test
    fun `the test needs no Trigger Device`() = runTest {
        everythingInPlace()
        repository.triggerDevice.value = null

        assertEquals(TestAvailability.Available, state(viewModel()).testAvailability)
    }

    @Test
    fun `a started test cannot be started again while it waits`() = runTest {
        everythingInPlace()
        val viewModel = viewModel()

        viewModel.startTest()

        val state = state(viewModel)
        assertEquals(HotspotTest.Waiting, state.test)
        assertEquals(TestAvailability.TestRunning, state.testAvailability)
    }

    private fun everythingInPlace() {
        repository.triggerDevice.value = CAR
        repository.pairedDevices.value = PairedDevices.Available(listOf(CAR))
    }

    private fun TestScope.viewModel() = MainViewModel(
        repository,
        languageSetting,
        hints,
        prerequisites,
        {},
        automation
    )

    private var automationInstance: HotspotAutomation? = null

    /** One per test, shared by every view model in it, like the singleton in the app. */
    private val TestScope.automation: HotspotAutomation
        get() = automationInstance ?: HotspotAutomation(
            hotspot,
            FakeNotifier(),
            repository,
            FakeDeviceConnections(),
            prerequisites,
            FakePhoneClock(testScheduler),
            backgroundScope
        ).also { automationInstance = it }

    /** Lets the Automation catch up first, like the screen, which shows each change as it comes. */
    private suspend fun TestScope.state(viewModel: MainViewModel): MainUiState {
        runCurrent()
        return viewModel.uiState.filterNotNull().first()
    }

    private suspend fun TestScope.shownTriggerDeviceName(): String? =
        viewModel().uiState.filterNotNull().first().triggerDevice?.name

    private suspend fun autoTurnOffHintShown(viewModel: MainViewModel): Boolean =
        viewModel.uiState.filterNotNull().first().showAutoTurnOffHint

    private suspend fun shownLanguage(viewModel: MainViewModel): AppLanguage =
        viewModel.uiState.filterNotNull().first().language
}

private val CAR = Device("01", "Car")

private class FakeAppLanguageSetting : AppLanguageSetting {
    override var language = AppLanguage.System
}
