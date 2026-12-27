package dev.pbaetz.hotspotautomation.bluetooth

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.pbaetz.hotspotautomation.di.ApplicationScope
import dev.pbaetz.hotspotautomation.domain.HotspotAutomation
import dev.pbaetz.hotspotautomation.handleAsync
import kotlinx.coroutines.CoroutineScope

/**
 * Passes Bluetooth connections and disconnections on to [HotspotAutomation]. Declared in the
 * manifest, so that it also works while the app is not open.
 */
class BluetoothConnectionReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun automation(): HotspotAutomation

        @ApplicationScope
        fun scope(): CoroutineScope
    }

    override fun onReceive(context: Context, intent: Intent) {
        val dependencies = EntryPointAccessors.fromApplication<Dependencies>(context)
        val automation = dependencies.automation()
        val scope = dependencies.scope()
        val address = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            ?.address ?: return
        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> handleAsync(scope) { automation.onDeviceConnected(address) }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> handleAsync(scope) { automation.onDeviceDisconnected(address) }
        }
    }
}
