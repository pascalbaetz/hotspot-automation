package dev.pbaetz.hotspotautomation.bluetooth

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.PairedDevices
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

class PairedDevicesSource @Inject constructor(@param:ApplicationContext private val context: Context) {
    val pairedDevices: Flow<PairedDevices> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(readPairedDevices())
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        // Bluetooth runs as a separate app, so an unexported receiver would not get its broadcasts.
        // Other apps cannot send them, because both actions are protected.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        trySend(readPairedDevices())
        awaitClose { context.unregisterReceiver(receiver) }
    }.conflate().distinctUntilChanged()

    private fun readPairedDevices(): PairedDevices {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        return when {
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED ->
                PairedDevices.PermissionMissing

            adapter?.isEnabled != true -> PairedDevices.BluetoothOff

            else -> PairedDevices.Available(
                adapter.bondedDevices.orEmpty()
                    // The alias is the name the user sees in Android's settings.
                    .map { Device(address = it.address, name = it.alias ?: it.address) }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            )
        }
    }
}
