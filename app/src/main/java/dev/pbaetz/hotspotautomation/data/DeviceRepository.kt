package dev.pbaetz.hotspotautomation.data

import kotlinx.coroutines.flow.Flow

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
}
