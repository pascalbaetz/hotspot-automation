package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.DeviceRepository
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Holds all rules about Sessions, the Grace Period and Owned Hotspots. It learns about Bluetooth
 * connections through [onDeviceConnected] and [onDeviceDisconnected], and runs the Grace Period in
 * [scope], whose clock is its only notion of time.
 */
class HotspotAutomation(
    private val hotspot: HotspotController,
    private val deviceRepository: DeviceRepository,
    private val scope: CoroutineScope
) {
    private val mutableStatus = MutableStateFlow<AutomationStatus>(AutomationStatus.NoSession)
    val status: StateFlow<AutomationStatus> = mutableStatus.asStateFlow()

    private val mutableGracePeriodRunning = MutableStateFlow(false)

    /** Whether the Trigger Device has disconnected and the Session ends unless it reconnects. */
    val gracePeriodRunning: StateFlow<Boolean> = mutableGracePeriodRunning.asStateFlow()

    /** Handles one event at a time, so that each one sees the state the previous one left. */
    private val mutex = Mutex()
    private var gracePeriod: Job? = null

    /**
     * Runs while the Automation owns the hotspot, and completes as soon as the hotspot goes off: a
     * Release, unless the Automation turned it off itself, which it only does after cancelling this.
     */
    private var ownership: Job? = null

    /** Returns once the event has been handled, including turning the hotspot on. */
    suspend fun onDeviceConnected(address: String) {
        if (!isTriggerDevice(address)) return
        mutex.withLock {
            if (status.value != AutomationStatus.NoSession) {
                // A reconnect within the Grace Period continues the Session.
                gracePeriod?.cancel()
                mutableGracePeriodRunning.value = false
                return
            }
            mutableStatus.value = AutomationStatus.InSession
            if (!hotspot.isOn.first()) takeOwnership()
        }
    }

    /** Returns once the event has been handled. The Grace Period then runs in the background. */
    suspend fun onDeviceDisconnected(address: String) {
        if (!isTriggerDevice(address)) return
        mutex.withLock {
            if (status.value == AutomationStatus.NoSession || gracePeriodRunning.value) return
            mutableGracePeriodRunning.value = true
            gracePeriod = scope.launch {
                delay(GRACE_PERIOD)
                mutex.withLock { endSession() }
            }
        }
    }

    private suspend fun takeOwnership() {
        // Watches from before the hotspot comes on, so that no turn-off by someone else is missed,
        // however soon it follows.
        val watch = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            hotspot.isOn.dropWhile { on -> !on }.first { on -> !on }
            // Unless the Session has just ended, and with it the ownership.
            mutableStatus.compareAndSet(AutomationStatus.InSession, AutomationStatus.Released)
        }
        if (hotspot.turnOn()) ownership = watch else watch.cancel()
    }

    private suspend fun endSession() {
        ownership?.let { watch ->
            if (watch.isActive) {
                watch.cancel()
                hotspot.turnOff()
            }
        }
        ownership = null
        mutableGracePeriodRunning.value = false
        mutableStatus.value = AutomationStatus.NoSession
    }

    private suspend fun isTriggerDevice(address: String) = deviceRepository.triggerDevice.first()?.address == address

    companion object {
        val GRACE_PERIOD = 30.seconds
    }
}
