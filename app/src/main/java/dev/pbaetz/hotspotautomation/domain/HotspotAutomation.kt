package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.data.FailedToggle
import dev.pbaetz.hotspotautomation.data.HotspotOwnership
import dev.pbaetz.hotspotautomation.data.SessionRecord
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Holds all rules about Sessions, the Grace Period and Owned Hotspots. It learns about Bluetooth
 * connections through [onDeviceConnected] and [onDeviceDisconnected], and observes the settings in
 * [deviceRepository]. It runs in [scope], which lives as long as the app process.
 *
 * The Session is persisted, so that a new instance in a restarted process continues it, unless the
 * phone has restarted in between. Time comes from [clock], so that the Grace Period also counts
 * while the phone sleeps or the process is gone.
 */
class HotspotAutomation(
    private val hotspot: HotspotController,
    private val notifier: Notifier,
    private val deviceRepository: DeviceRepository,
    private val connections: DeviceConnections,
    private val clock: PhoneClock,
    private val scope: CoroutineScope
) {
    private val mutableStatus = MutableStateFlow<AutomationStatus>(AutomationStatus.NoSession)
    val status: StateFlow<AutomationStatus> = mutableStatus.asStateFlow()

    private val mutableGracePeriodRunning = MutableStateFlow(false)

    /** Whether the Trigger Device has disconnected and the Session ends unless it reconnects. */
    val gracePeriodRunning: StateFlow<Boolean> = mutableGracePeriodRunning.asStateFlow()

    /** What the Automation last failed to do with the hotspot, until turning it on or off works again. */
    val lastFailedToggle: Flow<FailedToggle?> = deviceRepository.lastFailedToggle

    /** Handles one event at a time, so that each one sees the state the previous one left. */
    private val mutex = Mutex()

    /** The running Session as it is persisted, or null if there is none. */
    private var session: SessionRecord? = null
    private var enabled = true
    private var gracePeriod: Job? = null

    /**
     * Runs while the Automation owns the hotspot, and completes as soon as the hotspot goes off: a
     * Release, unless the Automation turned it off itself, which it only does after cancelling this.
     */
    private var ownership: Job? = null

    /** Picks up the Session of a previous process. Every event waits for it. */
    private val restoration = scope.launch { mutex.withLock { restoreSession() } }

    init {
        scope.launch {
            restoration.join()
            combine(deviceRepository.automationEnabled, deviceRepository.triggerDevice) { enabled, device ->
                enabled to device?.address
            }.collect { (enabled, address) -> mutex.withLock { applySettings(enabled, address) } }
        }
    }

    /** Returns once the event has been handled, including turning the hotspot on. */
    suspend fun onDeviceConnected(address: String) {
        restoration.join()
        mutex.withLock {
            val enabled = deviceRepository.automationEnabled.first()
            val triggerDeviceAddress = deviceRepository.triggerDevice.first()?.address
            // The settings may have changed just now, before the Automation could notice.
            applySettings(enabled, triggerDeviceAddress)
            if (!enabled || triggerDeviceAddress != address) return
            val current = session
            if (current != null) {
                val disconnectedAt = current.disconnectedAt
                if (disconnectedAt == null || !gracePeriodOver(disconnectedAt)) {
                    // A reconnect within the Grace Period continues the Session.
                    stopGracePeriod()
                    if (disconnectedAt != null) save(current.copy(disconnectedAt = null))
                    return
                }
                // The phone slept through the end of the Grace Period, so its timer has not fired yet.
                endSession()
            }
            startSession(address)
        }
    }

    /** Returns once the event has been handled. The Grace Period then runs in the background. */
    suspend fun onDeviceDisconnected(address: String) {
        restoration.join()
        mutex.withLock {
            val current = session ?: return
            if (current.triggerDeviceAddress != address || current.disconnectedAt != null) return
            val now = clock.sinceBoot()
            save(current.copy(disconnectedAt = now))
            startGracePeriod(now)
        }
    }

    private suspend fun restoreSession() {
        enabled = deviceRepository.automationEnabled.first()
        mutableStatus.value = idleStatus()
        val stored = deviceRepository.session.first() ?: return
        val triggerDeviceAddress = deviceRepository.triggerDevice.first()?.address
        // Restarting the phone ends the Session. So do the settings, if the previous process died
        // before it could end the Session with a Release.
        val ended = stored.bootCount != clock.bootCount() ||
            !enabled ||
            stored.triggerDeviceAddress != triggerDeviceAddress
        if (ended) {
            deviceRepository.saveSession(null)
            return
        }
        session = stored
        mutableStatus.value = when (stored.ownership) {
            HotspotOwnership.Released -> AutomationStatus.Released
            else -> AutomationStatus.InSession
        }
        // Completes at once if the hotspot went off while the process was gone: a Release as well.
        if (stored.ownership == HotspotOwnership.Owned) ownership = watchForRelease(waitForOnFirst = false)
        val disconnectedAt = stored.disconnectedAt
            ?: clock.sinceBoot().takeIf { connections.isConnected(stored.triggerDeviceAddress) == false }
                ?.also { now -> save(stored.copy(disconnectedAt = now)) }
        disconnectedAt?.let(::startGracePeriod)
    }

    /** Pausing the Automation or choosing a different Trigger Device ends the Session with a Release. */
    private suspend fun applySettings(enabled: Boolean, triggerDeviceAddress: String?) {
        this.enabled = enabled
        val current = session
        if (current != null && (!enabled || current.triggerDeviceAddress != triggerDeviceAddress)) {
            ownership?.cancel()
            ownership = null
            endSession()
        }
        if (session == null) mutableStatus.value = idleStatus()
    }

    private suspend fun startSession(address: String) {
        mutableStatus.value = AutomationStatus.InSession
        save(SessionRecord(clock.bootCount(), address, HotspotOwnership.NotOwned, disconnectedAt = null))
        if (!hotspot.isOn.first()) takeOwnership()
    }

    private suspend fun takeOwnership() {
        // Saved only once the hotspot is on. Should the process die in between, the hotspot stays on
        // rather than a hotspot turned on by someone else being turned off.
        // Known and accepted: turnOn also succeeds if someone else turns the hotspot on while Quick
        // Settings opens, or before the retry. The Automation then owns a hotspot it did not turn on
        // and notifies about it. Telling the two apart in HotspotController is not worth it.
        val turnedOn = withRetry {
            val watch = watchForRelease(waitForOnFirst = true)
            hotspot.turnOn().also { on -> if (on) ownership = watch else watch.cancel() }
        }
        if (turnedOn) updateOwnership(HotspotOwnership.Owned)
        report(FailedToggle.TurnOn, turnedOn)
    }

    /** Tries once more after [RETRY_DELAY] if the first attempt fails. Returns whether one succeeded. */
    private suspend fun withRetry(attempt: suspend () -> Boolean): Boolean {
        if (attempt()) return true
        delay(RETRY_DELAY)
        return attempt()
    }

    /**
     * Watches from now on, so that no turn-off by someone else is missed, however soon it follows.
     * With [waitForOnFirst], it first waits for the hotspot to come on, because the Automation is about
     * to turn it on.
     */
    private fun watchForRelease(waitForOnFirst: Boolean): Job {
        val watch = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            hotspot.isOn.dropWhile { on -> waitForOnFirst && !on }.first { on -> !on }
        }
        watch.invokeOnCompletion { cause -> if (cause == null) onRelease(watch) }
        return watch
    }

    private fun onRelease(watch: Job) {
        // Unless the Session has just ended, and with it the ownership.
        mutableStatus.compareAndSet(AutomationStatus.InSession, AutomationStatus.Released)
        scope.launch {
            mutex.withLock {
                if (ownership === watch) {
                    ownership = null
                    updateOwnership(HotspotOwnership.Released)
                }
            }
        }
    }

    private fun startGracePeriod(disconnectedAt: Duration) {
        mutableGracePeriodRunning.value = true
        gracePeriod = scope.launch {
            delay(GRACE_PERIOD - (clock.sinceBoot() - disconnectedAt))
            mutex.withLock {
                // So that ending the Session does not cancel this very coroutine.
                gracePeriod = null
                endSession()
            }
        }
    }

    private fun stopGracePeriod() {
        gracePeriod?.cancel()
        gracePeriod = null
        mutableGracePeriodRunning.value = false
    }

    private fun gracePeriodOver(disconnectedAt: Duration) = clock.sinceBoot() - disconnectedAt >= GRACE_PERIOD

    /** Turns an Owned Hotspot off. */
    private suspend fun endSession() {
        ownership?.let { watch ->
            if (watch.isActive) {
                watch.cancel()
                // Like turnOn, it may notify about a turn-off by someone else in the same moment.
                report(FailedToggle.TurnOff, withRetry { hotspot.turnOff() })
            }
        }
        ownership = null
        stopGracePeriod()
        save(null)
        mutableStatus.value = idleStatus()
    }

    /**
     * Notifies about the outcome of [toggle]. A failure is kept as the last one until a toggle works
     * again, also if the user has turned notifications off.
     */
    private suspend fun report(toggle: FailedToggle, succeeded: Boolean) {
        deviceRepository.saveLastFailedToggle(if (succeeded) null else toggle)
        notify(
            when (toggle) {
                FailedToggle.TurnOn -> if (succeeded) Notifier::hotspotTurnedOn else Notifier::turningOnFailed
                FailedToggle.TurnOff -> if (succeeded) Notifier::hotspotTurnedOff else Notifier::turningOffFailed
            }
        )
    }

    /** Only if the user has not turned notifications off. */
    private suspend fun notify(send: Notifier.() -> Unit) {
        if (deviceRepository.notificationsEnabled.first()) notifier.send()
    }

    private fun idleStatus() = if (enabled) AutomationStatus.NoSession else AutomationStatus.Paused

    private suspend fun updateOwnership(ownership: HotspotOwnership) {
        session?.let { save(it.copy(ownership = ownership)) }
    }

    private suspend fun save(session: SessionRecord?) {
        this.session = session
        deviceRepository.saveSession(session)
    }

    companion object {
        val GRACE_PERIOD = 30.seconds

        /** How long to wait before trying a failed turn-on or turn-off once more. */
        val RETRY_DELAY = 5.seconds
    }
}
