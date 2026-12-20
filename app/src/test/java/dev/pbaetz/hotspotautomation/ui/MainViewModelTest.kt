package dev.pbaetz.hotspotautomation.ui

import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.data.PairedDevices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val repository = FakeDeviceRepository()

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

    private suspend fun shownTriggerDeviceName(): String? =
        MainViewModel(repository).uiState.filterNotNull().first().triggerDevice?.name
}

private class FakeDeviceRepository : DeviceRepository {
    override val pairedDevices = MutableStateFlow<PairedDevices>(PairedDevices.PermissionMissing)
    override val triggerDevice = MutableStateFlow<Device?>(null)

    override suspend fun setTriggerDevice(device: Device) {
        triggerDevice.value = device
    }
}
