package dev.pbaetz.hotspotautomation.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.pbaetz.hotspotautomation.bluetooth.PairedDevicesSource
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Singleton
class DefaultDeviceRepository @Inject constructor(
    pairedDevicesSource: PairedDevicesSource,
    private val dataStore: DataStore<Preferences>
) : DeviceRepository {
    override val pairedDevices: Flow<PairedDevices> = pairedDevicesSource.pairedDevices

    override val triggerDevice: Flow<Device?> = dataStore.data
        .map { preferences ->
            preferences[TRIGGER_DEVICE_ADDRESS]?.let { address ->
                Device(address = address, name = preferences[TRIGGER_DEVICE_NAME] ?: address)
            }
        }
        .distinctUntilChanged()

    override suspend fun setTriggerDevice(device: Device) {
        dataStore.edit { preferences ->
            preferences[TRIGGER_DEVICE_ADDRESS] = device.address
            // Android only reveals the name while Bluetooth is on and the permission is granted.
            preferences[TRIGGER_DEVICE_NAME] = device.name
        }
    }

    private companion object {
        val TRIGGER_DEVICE_ADDRESS = stringPreferencesKey("trigger_device_address")
        val TRIGGER_DEVICE_NAME = stringPreferencesKey("trigger_device_name")
    }
}
