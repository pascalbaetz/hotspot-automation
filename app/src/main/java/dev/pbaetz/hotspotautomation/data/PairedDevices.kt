package dev.pbaetz.hotspotautomation.data

/** The phone's paired Bluetooth devices, or the reason why they cannot be read. */
sealed interface PairedDevices {
    data object PermissionMissing : PairedDevices

    data object BluetoothOff : PairedDevices

    data class Available(val devices: List<Device>) : PairedDevices
}
