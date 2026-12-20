package dev.pbaetz.hotspotautomation.bluetooth

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.domain.DeviceConnections
import javax.inject.Inject

class BluetoothDeviceConnections @Inject constructor(@param:ApplicationContext private val context: Context) :
    DeviceConnections {
    override fun isConnected(address: String): Boolean? {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        val permitted =
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        return when {
            // Before Android 17, apps cannot ask whether a device is connected.
            Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN || !permitted || adapter == null -> null

            // With Bluetooth off, no device is connected.
            !adapter.isEnabled -> false

            // The connection events cover both transports.
            else -> adapter.getRemoteDevice(address).let { device ->
                device.isConnected(BluetoothDevice.TRANSPORT_BREDR) || device.isConnected(BluetoothDevice.TRANSPORT_LE)
            }
        }
    }
}
