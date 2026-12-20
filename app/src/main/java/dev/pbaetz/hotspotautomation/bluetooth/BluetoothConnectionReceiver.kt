package dev.pbaetz.hotspotautomation.bluetooth

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.pbaetz.hotspotautomation.di.ApplicationScope
import dev.pbaetz.hotspotautomation.domain.AutomationStatus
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
            BluetoothDevice.ACTION_ACL_CONNECTED -> scope.launch {
                gracePeriodWakeLock(context).run { if (isHeld) release() }
                automation.onDeviceConnected(address)
            }

            BluetoothDevice.ACTION_ACL_DISCONNECTED -> scope.launch {
                automation.onDeviceDisconnected(address)
                // Without it, the CPU may sleep through the end of the Grace Period.
                if (automation.status.value == AutomationStatus.InSession) {
                    gracePeriodWakeLock(context).acquire(GRACE_PERIOD_WAKE_LOCK.inWholeMilliseconds)
                }
            }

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
        /** Long enough to turn the hotspot off at the end of the Grace Period. */
        val GRACE_PERIOD_WAKE_LOCK = HotspotAutomation.GRACE_PERIOD + 30.seconds

        /** Android stops a receiver after 10 seconds. */
        val MAX_RECEIVER_TIME = 9.seconds

        private var wakeLock: PowerManager.WakeLock? = null

        @Synchronized
        fun gracePeriodWakeLock(context: Context): PowerManager.WakeLock = wakeLock
            ?: context.getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HotspotAutomation:gracePeriod")
                .apply { setReferenceCounted(false) }
                .also { wakeLock = it }
    }
}
