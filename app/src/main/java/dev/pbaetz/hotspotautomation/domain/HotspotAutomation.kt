package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.DeviceRepository
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private var ownsHotspot = false

    init {
        scope.launch {
            hotspot.isOn.collect { on ->
                if (!on) mutex.withLock { releaseIfTurnedOff() }
            }
        }
    }

    /** Returns once the event has been handled, including turning the hotspot on. */
    suspend fun onDeviceConnected(address: String) {
        if (!isTriggerDevice(address)) return
        mutex.withLock {
            if (status.value == AutomationStatus.InSession) {
                // A reconnect within the Grace Period continues the Session.
                gracePeriod?.cancel()
                mutableGracePeriodRunning.value = false
                return
            }
            mutableStatus.value = AutomationStatus.InSession
            ownsHotspot = !hotspot.isOn.first() && hotspot.turnOn()
        }
    }

    /** Returns once the event has been handled. The Grace Period then runs in the background. */
    suspend fun onDeviceDisconnected(address: String) {
        if (!isTriggerDevice(address)) return
        mutex.withLock {
            if (status.value != AutomationStatus.InSession || gracePeriodRunning.value) return
            mutableGracePeriodRunning.value = true
            gracePeriod = scope.launch {
                delay(GRACE_PERIOD)
                mutex.withLock { endSession() }
            }
        }
    }

    /**
     * Someone other than the Automation turned the Owned Hotspot off: the user or Android itself.
     * The Automation only turns it off while holding [mutex] and gives it up at the same time, so
     * an Owned Hotspot found off here was turned off by someone else.
     */
    private suspend fun releaseIfTurnedOff() {
        // The state may have changed again while waiting for the lock.
        if (ownsHotspot && !hotspot.isOn.first()) ownsHotspot = false
    }

    private suspend fun endSession() {
        if (ownsHotspot) hotspot.turnOff()
        ownsHotspot = false
        mutableGracePeriodRunning.value = false
        mutableStatus.value = AutomationStatus.NoSession
    }

    private suspend fun isTriggerDevice(address: String) = deviceRepository.triggerDevice.first()?.address == address

    companion object {
        val GRACE_PERIOD = 30.seconds
    }
}
