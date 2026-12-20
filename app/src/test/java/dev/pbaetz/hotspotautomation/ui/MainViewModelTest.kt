package dev.pbaetz.hotspotautomation.ui

import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.FakeDeviceRepository
import dev.pbaetz.hotspotautomation.data.FakeHintRepository
import dev.pbaetz.hotspotautomation.data.PairedDevices
import dev.pbaetz.hotspotautomation.domain.FakeDeviceConnections
import dev.pbaetz.hotspotautomation.domain.FakeHotspotController
import dev.pbaetz.hotspotautomation.domain.FakeNotifier
import dev.pbaetz.hotspotautomation.domain.FakePhoneClock
import dev.pbaetz.hotspotautomation.domain.HotspotAutomation
import dev.pbaetz.hotspotautomation.language.AppLanguage
import dev.pbaetz.hotspotautomation.language.AppLanguageSetting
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val repository = FakeDeviceRepository()
    private val languageSetting = FakeAppLanguageSetting()
    private val hints = FakeHintRepository()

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

    private fun TestScope.viewModel() = MainViewModel(
        repository,
        languageSetting,
        hints,
        HotspotAutomation(
            FakeHotspotController(),
            FakeNotifier(),
            repository,
            FakeDeviceConnections(),
            FakePhoneClock(testScheduler),
            backgroundScope
        )
    )

    private suspend fun TestScope.shownTriggerDeviceName(): String? =
        viewModel().uiState.filterNotNull().first().triggerDevice?.name

    private suspend fun autoTurnOffHintShown(viewModel: MainViewModel): Boolean =
        viewModel.uiState.filterNotNull().first().showAutoTurnOffHint

    private suspend fun shownLanguage(viewModel: MainViewModel): AppLanguage =
        viewModel.uiState.filterNotNull().first().language
}

private class FakeAppLanguageSetting : AppLanguageSetting {
    override var language = AppLanguage.System
}
