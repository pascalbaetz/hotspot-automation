package dev.pbaetz.hotspotautomation.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.yield

class FakeDeviceRepository : DeviceRepository {
    override val pairedDevices = MutableStateFlow<PairedDevices>(PairedDevices.PermissionMissing)
    override val triggerDevice = MutableStateFlow<Device?>(null)
    override val automationEnabled = MutableStateFlow(true)
    override val notificationsEnabled = MutableStateFlow(true)
    override val session = MutableStateFlow<SessionRecord?>(null)
    override val lastFailedToggle = MutableStateFlow<FailedToggle?>(null)

    override suspend fun setTriggerDevice(device: Device) {
        triggerDevice.value = device
    }

    override suspend fun setAutomationEnabled(enabled: Boolean) {
        automationEnabled.value = enabled
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        notificationsEnabled.value = enabled
    }

    override suspend fun saveSession(session: SessionRecord?) {
        // Like DataStore, it suspends, which fails in a cancelled coroutine.
        yield()
        this.session.value = session
    }

    override suspend fun saveLastFailedToggle(failed: FailedToggle?) {
        yield()
        lastFailedToggle.value = failed
    }
}
