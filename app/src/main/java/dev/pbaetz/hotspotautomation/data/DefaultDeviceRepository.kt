package dev.pbaetz.hotspotautomation.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.pbaetz.hotspotautomation.bluetooth.PairedDevicesSource
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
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

    override val automationEnabled: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[AUTOMATION_ENABLED] ?: true }
        .distinctUntilChanged()

    override suspend fun setAutomationEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[AUTOMATION_ENABLED] = enabled }
    }

    override val notificationsEnabled: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[NOTIFICATIONS_ENABLED] ?: true }
        .distinctUntilChanged()

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[NOTIFICATIONS_ENABLED] = enabled }
    }

    override val session: Flow<SessionRecord?> = dataStore.data
        .map { preferences ->
            val bootCount = preferences[SESSION_BOOT_COUNT]
            val address = preferences[SESSION_TRIGGER_DEVICE_ADDRESS]
            val ownership = HotspotOwnership.entries.find { it.name == preferences[SESSION_OWNERSHIP] }
            if (bootCount == null || address == null || ownership == null) return@map null
            SessionRecord(
                bootCount = bootCount,
                triggerDeviceAddress = address,
                ownership = ownership,
                disconnectedAt = preferences[SESSION_DISCONNECTED_AT_MILLIS]?.milliseconds
            )
        }
        .distinctUntilChanged()

    override suspend fun saveSession(session: SessionRecord?) {
        dataStore.edit { preferences ->
            preferences.remove(SESSION_DISCONNECTED_AT_MILLIS)
            if (session == null) {
                preferences.remove(SESSION_BOOT_COUNT)
                preferences.remove(SESSION_TRIGGER_DEVICE_ADDRESS)
                preferences.remove(SESSION_OWNERSHIP)
            } else {
                preferences[SESSION_BOOT_COUNT] = session.bootCount
                preferences[SESSION_TRIGGER_DEVICE_ADDRESS] = session.triggerDeviceAddress
                preferences[SESSION_OWNERSHIP] = session.ownership.name
                session.disconnectedAt?.let { preferences[SESSION_DISCONNECTED_AT_MILLIS] = it.inWholeMilliseconds }
            }
        }
    }

    override val lastFailedToggle: Flow<FailedToggle?> = dataStore.data
        .map { preferences ->
            Toggle.entries.find { it.name == preferences[LAST_FAILED_TOGGLE] }?.let { toggle ->
                // Failures saved before the reason was recorded have none.
                val reason = SwitchFailure.entries.find { it.name == preferences[LAST_FAILED_TOGGLE_REASON] }
                FailedToggle(toggle, reason ?: SwitchFailure.NoResponse)
            }
        }
        .distinctUntilChanged()

    override suspend fun saveLastFailedToggle(failed: FailedToggle?) {
        dataStore.edit { preferences ->
            if (failed == null) {
                preferences.remove(LAST_FAILED_TOGGLE)
                preferences.remove(LAST_FAILED_TOGGLE_REASON)
            } else {
                preferences[LAST_FAILED_TOGGLE] = failed.toggle.name
                preferences[LAST_FAILED_TOGGLE_REASON] = failed.reason.name
            }
        }
    }

    private companion object {
        val TRIGGER_DEVICE_ADDRESS = stringPreferencesKey("trigger_device_address")
        val TRIGGER_DEVICE_NAME = stringPreferencesKey("trigger_device_name")
        val AUTOMATION_ENABLED = booleanPreferencesKey("automation_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val SESSION_BOOT_COUNT = intPreferencesKey("session_boot_count")
        val SESSION_TRIGGER_DEVICE_ADDRESS = stringPreferencesKey("session_trigger_device_address")
        val SESSION_OWNERSHIP = stringPreferencesKey("session_ownership")
        val SESSION_DISCONNECTED_AT_MILLIS = longPreferencesKey("session_disconnected_at_millis")
        val LAST_FAILED_TOGGLE = stringPreferencesKey("last_failed_toggle")
        val LAST_FAILED_TOGGLE_REASON = stringPreferencesKey("last_failed_toggle_reason")
    }
}
