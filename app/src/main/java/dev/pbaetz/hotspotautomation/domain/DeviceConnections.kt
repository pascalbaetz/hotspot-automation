package dev.pbaetz.hotspotautomation.domain

/** Tells whether a Bluetooth device is connected right now, for when a connection event was missed. */
fun interface DeviceConnections {
    /** Null if the phone cannot tell. */
    fun isConnected(address: String): Boolean?
}
