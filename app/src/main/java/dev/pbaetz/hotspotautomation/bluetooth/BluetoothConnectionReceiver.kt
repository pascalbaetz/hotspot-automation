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
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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
        val handling = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> scope.launch { automation.onDeviceConnected(address) }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> scope.launch { automation.onDeviceDisconnected(address) }
            else -> return
        }
        // Keeps the process awake while the event is handled, as far as Android allows.
        val pending = goAsync()
        scope.launch {
            withTimeoutOrNull(MAX_RECEIVER_TIME) { handling.join() }
            pending.finish()
        }
    }

    private companion object {
        /** Android stops a receiver after 10 seconds. */
        val MAX_RECEIVER_TIME = 9.seconds
    }
}
