package dev.pbaetz.hotspotautomation.data

import kotlinx.coroutines.flow.Flow

/** The paired devices, the Trigger Device, the settings of the Automation, the persisted Session and the last
 * failed toggle. */
interface DeviceRepository {
    /**
     * Follows changes while it is collected, except for the Bluetooth permission: Android does not
     * announce when that is granted, so collect again to notice it.
     */
    val pairedDevices: Flow<PairedDevices>

    /** The Trigger Device, or null if none has been chosen. It may no longer be paired. */
    val triggerDevice: Flow<Device?>

    /** Makes [device] the Trigger Device, replacing the previous one. */
    suspend fun setTriggerDevice(device: Device)

    /** Whether the Automation is enabled rather than paused. True until it is first paused. */
    val automationEnabled: Flow<Boolean>

    suspend fun setAutomationEnabled(enabled: Boolean)

    /** Whether the app may show notifications at all. True until the user turns them off. */
    val notificationsEnabled: Flow<Boolean>

    suspend fun setNotificationsEnabled(enabled: Boolean)

    /** The running Session, or null if there is none. */
    val session: Flow<SessionRecord?>

    /** Replaces the persisted Session; null removes it. */
    suspend fun saveSession(session: SessionRecord?)

    /** What the Automation last failed to do, or null if its last attempt worked or nothing has failed. */
    val lastFailedToggle: Flow<FailedToggle?>

    suspend fun saveLastFailedToggle(toggle: FailedToggle?)
}
