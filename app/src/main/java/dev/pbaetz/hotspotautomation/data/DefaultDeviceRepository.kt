package dev.pbaetz.hotspotautomation.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room3.withWriteTransaction
import dev.pbaetz.hotspotautomation.bluetooth.PairedDevicesSource
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Singleton
class DefaultDeviceRepository @Inject constructor(
    pairedDevicesSource: PairedDevicesSource,
    private val dataStore: DataStore<Preferences>,
    private val database: AppDatabase
) : DeviceRepository {
    private val triggerDevices = database.triggerDeviceDao()

    override val pairedDevices: Flow<PairedDevices> = pairedDevicesSource.pairedDevices

    override val triggerDevice: Flow<Device?> = triggerDevices.active()
        .map { row -> row?.let { Device(address = it.address, name = it.name) } }
        .distinctUntilChanged()

    override suspend fun setTriggerDevice(device: Device) {
        // At most one device is active. Only this function ensures that; the schema allows several.
        database.withWriteTransaction {
            triggerDevices.deactivateAll()
            triggerDevices.upsert(TriggerDeviceEntity(device.address, device.name, active = true))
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
            // Version 0.1.0 kept no id, start and outcome. A Session that it started ends with the update,
            // because no Trigger Device is chosen after that, so it counts as none right away.
            val id = preferences[SESSION_ID]?.let(UUID::fromString)
            val startedAt = preferences[SESSION_STARTED_AT_MILLIS]?.let(Instant::fromEpochMilliseconds)
            val outcome = StoredOutcome.entries.find { it.name == preferences[SESSION_OUTCOME] }?.withReason(
                SwitchFailure.entries.find { it.name == preferences[SESSION_OUTCOME_REASON] }
            )
            if (id == null || startedAt == null || outcome == null) return@map null
            val bootCount = preferences[SESSION_BOOT_COUNT]
            val address = preferences[SESSION_TRIGGER_DEVICE_ADDRESS]
            val ownership = HotspotOwnership.entries.find { it.name == preferences[SESSION_OWNERSHIP] }
            if (bootCount == null || address == null || ownership == null) return@map null
            SessionRecord(
                id = id,
                bootCount = bootCount,
                triggerDeviceAddress = address,
                ownership = ownership,
                disconnectedAt = preferences[SESSION_DISCONNECTED_AT_MILLIS]?.milliseconds,
                startedAt = startedAt,
                outcome = outcome
            )
        }
        .distinctUntilChanged()

    override suspend fun saveSession(session: SessionRecord?) {
        dataStore.edit { preferences ->
            // Not every Session has these.
            preferences.remove(SESSION_DISCONNECTED_AT_MILLIS)
            preferences.remove(SESSION_OUTCOME_REASON)
            if (session == null) {
                preferences.remove(SESSION_ID)
                preferences.remove(SESSION_STARTED_AT_MILLIS)
                preferences.remove(SESSION_OUTCOME)
                preferences.remove(SESSION_BOOT_COUNT)
                preferences.remove(SESSION_TRIGGER_DEVICE_ADDRESS)
                preferences.remove(SESSION_OWNERSHIP)
            } else {
                preferences[SESSION_ID] = session.id.toString()
                preferences[SESSION_BOOT_COUNT] = session.bootCount
                preferences[SESSION_TRIGGER_DEVICE_ADDRESS] = session.triggerDeviceAddress
                preferences[SESSION_OWNERSHIP] = session.ownership.name
                session.disconnectedAt?.let { preferences[SESSION_DISCONNECTED_AT_MILLIS] = it.inWholeMilliseconds }
                preferences[SESSION_STARTED_AT_MILLIS] = session.startedAt.toEpochMilliseconds()
                preferences[SESSION_OUTCOME] = session.outcome.stored.name
                session.outcome.failureReason?.let { preferences[SESSION_OUTCOME_REASON] = it.name }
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
        val AUTOMATION_ENABLED = booleanPreferencesKey("automation_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val SESSION_ID = stringPreferencesKey("session_id")
        val SESSION_BOOT_COUNT = intPreferencesKey("session_boot_count")
        val SESSION_TRIGGER_DEVICE_ADDRESS = stringPreferencesKey("session_trigger_device_address")
        val SESSION_OWNERSHIP = stringPreferencesKey("session_ownership")
        val SESSION_DISCONNECTED_AT_MILLIS = longPreferencesKey("session_disconnected_at_millis")
        val SESSION_STARTED_AT_MILLIS = longPreferencesKey("session_started_at_millis")
        val SESSION_OUTCOME = stringPreferencesKey("session_outcome")
        val SESSION_OUTCOME_REASON = stringPreferencesKey("session_outcome_reason")
        val LAST_FAILED_TOGGLE = stringPreferencesKey("last_failed_toggle")
        val LAST_FAILED_TOGGLE_REASON = stringPreferencesKey("last_failed_toggle_reason")
    }
}
