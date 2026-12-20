package dev.pbaetz.hotspotautomation.data

import kotlinx.coroutines.flow.MutableStateFlow

class FakeDeviceRepository : DeviceRepository {
    override val pairedDevices = MutableStateFlow<PairedDevices>(PairedDevices.PermissionMissing)
    override val triggerDevice = MutableStateFlow<Device?>(null)

    override suspend fun setTriggerDevice(device: Device) {
        triggerDevice.value = device
    }
}
