package dev.pbaetz.hotspotautomation.domain

/** Knows only the connections a test tells it about. */
class FakeDeviceConnections : DeviceConnections {
    val connected = mutableMapOf<String, Boolean>()

    override fun isConnected(address: String): Boolean? = connected[address]
}
