package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.data.FailedToggle
import dev.pbaetz.hotspotautomation.data.HotspotOwnership
import dev.pbaetz.hotspotautomation.data.SessionHistoryRepository
import dev.pbaetz.hotspotautomation.data.SessionOutcome
import dev.pbaetz.hotspotautomation.data.SessionRecord
import dev.pbaetz.hotspotautomation.data.SwitchFailure
import dev.pbaetz.hotspotautomation.data.Toggle
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Holds all rules about Sessions, the Grace Period and Owned Hotspots. It learns about Bluetooth
 * connections through [onDeviceConnected] and [onDeviceDisconnected], and observes the settings in
 * [deviceRepository]. It runs in [scope], which lives as long as the app process.
 *
 * The Session is persisted, so that a new instance in a restarted process continues it, unless the
 * phone has restarted in between. Once it has ended, it goes to the [history]. Time comes from
 * [clock], so that the Grace Period also counts while the phone sleeps or the process is gone.
 */
class HotspotAutomation(
    private val hotspot: HotspotController,
    private val notifier: Notifier,
    private val deviceRepository: DeviceRepository,
    private val history: SessionHistoryRepository,
    private val connections: DeviceConnections,
    private val prerequisites: Prerequisites,
    private val clock: PhoneClock,
    private val scope: CoroutineScope
) {
    private val mutableStatus = MutableStateFlow<AutomationStatus>(AutomationStatus.NoSession)
    val status: StateFlow<AutomationStatus> = mutableStatus.asStateFlow()

    /** Handles one event at a time, so that each one sees the state the previous one left. */
    private val mutex = Mutex()

    /** Ends the Session once the Trigger Device has stayed disconnected for the whole Grace Period. */
    private val gracePeriod = LockedTimer(scope, mutex)

    /** The second attempt to turn the hotspot on or off, while it waits for [RETRY_DELAY]. */
    private val retry = LockedTimer(scope, mutex)

    /** Runs a test once the user has had time to lock the phone. */
    private val testTimer = LockedTimer(scope, mutex)

    private val mutableTest = MutableStateFlow<HotspotTest>(HotspotTest.None)

    /** The test the user started last, see [startTest]. */
    val test: StateFlow<HotspotTest> = mutableTest.asStateFlow()

    /** Whether the Trigger Device has disconnected and the Session ends unless it reconnects. */
    val gracePeriodRunning: StateFlow<Boolean> = gracePeriod.running

    /**
     * Whether a timer is running that must fire on time: the Grace Period, a second attempt, or a
     * test that waits for the phone to be locked.
     */
    val keepAwake: StateFlow<Boolean> =
        combine(gracePeriod.running, retry.running, testTimer.running) { gracePeriod, retry, test ->
            gracePeriod || retry || test
        }.stateIn(scope, SharingStarted.Eagerly, false)

    /** What the Automation last failed to do with the hotspot, until turning it on or off works again. */
    val lastFailedToggle: Flow<FailedToggle?> = deviceRepository.lastFailedToggle

    /** The running Session as it is persisted, or null if there is none. */
    private var session: SessionRecord? = null
    private var enabled = true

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
                    gracePeriod.cancel()
                    if (disconnectedAt != null) save(current.copy(disconnectedAt = null))
                    return
                }
                // The phone slept through the end of the Grace Period, so its timer has not fired yet.
                endSession()
            }
            startSessionUnlessBlocked(address)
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

    /**
     * Starts a test of switching the hotspot, after [TEST_DELAY]. It is not a Session and never
     * creates an Owned Hotspot. Does nothing during a Session, while a prerequisite is missing, or
     * while a test is already waiting. Returns once the test is waiting; it then runs in the background.
     */
    suspend fun startTest() {
        restoration.join()
        mutex.withLock {
            if (session != null || testTimer.running.value || prerequisites.missing().isNotEmpty()) return
            mutableTest.value = HotspotTest.Waiting
            testTimer.start(TEST_DELAY) { runTest() }
        }
    }

    /** Holds the lock throughout, so that a Session waits until the original state is restored. */
    private suspend fun runTest() {
        mutableTest.value = HotspotTest.Running
        val original = hotspot.isOn.first()
        val switched = switchTo(!original)
        // Does nothing if the hotspot is still in its original state.
        val restored = switchTo(original)
        mutableTest.value = HotspotTest.Finished(
            when {
                restored is SwitchResult.Failed -> TestResult.RestoreFailed(restored.reason)
                switched is SwitchResult.Failed -> TestResult.SwitchFailed(switched.reason)
                else -> TestResult.Passed
            }
        )
    }

    private suspend fun switchTo(on: Boolean) = if (on) hotspot.turnOn() else hotspot.turnOff()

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
            record(stored, endedAt = clock.now())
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

    /**
     * Without the prerequisites, turning the hotspot on fails anyway, and only after trying twice. So
     * no Session starts, and the user learns what is missing.
     */
    private suspend fun startSessionUnlessBlocked(address: String) {
        val missing = prerequisites.missing()
        if (missing.isEmpty()) startSession(address) else notify { prerequisitesMissing(missing) }
    }

    private suspend fun startSession(address: String) {
        // A pending second attempt to turn the hotspot off would undo the new Session.
        retry.cancel()
        // The Session takes precedence over a test that has not begun. One that has begun already
        // holds the lock until it has restored the hotspot.
        if (testTimer.running.value) {
            testTimer.cancel()
            mutableTest.value = HotspotTest.Finished(TestResult.Cancelled)
        }
        mutableStatus.value = AutomationStatus.InSession
        val alreadyOn = hotspot.isOn.first()
        save(
            SessionRecord(
                bootCount = clock.bootCount(),
                triggerDeviceAddress = address,
                ownership = HotspotOwnership.NotOwned,
                disconnectedAt = null,
                startedAt = clock.now(),
                // Should the process die while it turns the hotspot on, nobody saw that work.
                outcome = if (alreadyOn) {
                    SessionOutcome.AlreadyOn
                } else {
                    SessionOutcome.TurningOnFailed(SwitchFailure.NoResponse)
                }
            )
        )
        if (!alreadyOn) takeOwnership()
    }

    /**
     * Tries once more after [RETRY_DELAY] if the first attempt fails, unless the hotspot has come on in
     * the meantime. Reports an error after the second failure.
     */
    private suspend fun takeOwnership(secondAttempt: Boolean = false) {
        val watch = watchForRelease(waitForOnFirst = true)
        // Saved only once the hotspot is on. Should the process die in between, the hotspot stays on
        // rather than a hotspot turned on by someone else being turned off.
        // Known and accepted: turnOn also succeeds if someone else turns the hotspot on while Quick
        // Settings opens. The Automation then owns a hotspot it did not turn on and notifies about it.
        // The window is about a second, so telling the two apart in HotspotController is not worth it.
        val result = hotspot.turnOn()
        when (result) {
            SwitchResult.Switched -> {
                ownership = watch
                updateSession { copy(ownership = HotspotOwnership.Owned, outcome = SessionOutcome.TurnedOn) }
                report(Toggle.TurnOn, result)
            }

            is SwitchResult.Failed -> {
                watch.cancel()
                // Also after the first attempt, because the Session may end before the second one.
                updateSession { copy(outcome = SessionOutcome.TurningOnFailed(result.reason)) }
                if (secondAttempt) {
                    report(Toggle.TurnOn, result)
                } else {
                    retry.start(RETRY_DELAY) {
                        if (hotspot.isOn.first()) {
                            updateSession { copy(outcome = SessionOutcome.AlreadyOn) }
                        } else {
                            takeOwnership(secondAttempt = true)
                        }
                    }
                }
            }
        }
    }

    /**
     * Turns an Owned Hotspot off. Tries once more after [RETRY_DELAY] if the first attempt fails, unless
     * someone else has switched the hotspot in the meantime. After the second failure, it reports an error
     * and changes the Session that started at [sessionStart], which has ended and been recorded by then.
     */
    private suspend fun turnOff(sessionStart: Instant?, secondAttempt: Boolean = false) {
        val result = hotspot.turnOff()
        when {
            // Like turnOn, it may notify about a turn-off by someone else in the same moment.
            result == SwitchResult.Switched || secondAttempt -> {
                if (result is SwitchResult.Failed && sessionStart != null) {
                    history.changeOutcome(sessionStart, SessionOutcome.TurningOffFailed(result.reason))
                }
                report(Toggle.TurnOff, result)
            }

            else -> {
                // A turn-off by someone else, even if followed by a turn-on, means the hotspot is
                // no longer the one the Automation turned on.
                val untouched = scope.launch(start = CoroutineStart.UNDISPATCHED) { hotspot.isOn.first { on -> !on } }
                retry.start(RETRY_DELAY) { if (untouched.isActive) turnOff(sessionStart, secondAttempt = true) }
                    .invokeOnCompletion { untouched.cancel() }
            }
        }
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
                    updateSession { copy(ownership = HotspotOwnership.Released) }
                }
            }
        }
    }

    private fun startGracePeriod(disconnectedAt: Duration) {
        gracePeriod.start(GRACE_PERIOD - (clock.sinceBoot() - disconnectedAt)) { endSession() }
    }

    private fun gracePeriodOver(disconnectedAt: Duration) = clock.sinceBoot() - disconnectedAt >= GRACE_PERIOD

    /** Turns an Owned Hotspot off, and adds the Session to the Session History. */
    private suspend fun endSession() {
        val endedAt = clock.now()
        retry.cancel()
        ownership?.let { watch ->
            if (watch.isActive) {
                watch.cancel()
                turnOff(session?.startedAt)
            }
        }
        ownership = null
        gracePeriod.cancel()
        session?.let { record(it, endedAt) }
        save(null)
        mutableStatus.value = idleStatus()
    }

    /** Leaves out a Session from before the app kept the start time. */
    private suspend fun record(session: SessionRecord, endedAt: Instant) {
        val startedAt = session.startedAt ?: return
        val outcome = session.outcome ?: return
        history.record(startedAt, endedAt, session.triggerDeviceAddress, outcome)
    }

    /**
     * Notifies about the outcome of [toggle]. A failure is kept as the last one until a toggle works
     * again, also if the user has turned notifications off. Then its notification goes as well.
     */
    private suspend fun report(toggle: Toggle, result: SwitchResult) {
        val failure = (result as? SwitchResult.Failed)?.reason
        // Also with notifications turned off: a notification from before would otherwise stay.
        if (failure == null && deviceRepository.lastFailedToggle.first() != null) notifier.dismissFailure()
        deviceRepository.saveLastFailedToggle(failure?.let { FailedToggle(toggle, it) })
        notify {
            when (toggle) {
                Toggle.TurnOn -> if (failure == null) hotspotTurnedOn() else turningOnFailed(failure)
                Toggle.TurnOff -> if (failure == null) hotspotTurnedOff() else turningOffFailed(failure)
            }
        }
    }

    /** Only if the user has not turned notifications off. */
    private suspend fun notify(send: Notifier.() -> Unit) {
        if (deviceRepository.notificationsEnabled.first()) notifier.send()
    }

    private fun idleStatus() = if (enabled) AutomationStatus.NoSession else AutomationStatus.Paused

    private suspend fun updateSession(change: SessionRecord.() -> SessionRecord) {
        session?.let { save(it.change()) }
    }

    private suspend fun save(session: SessionRecord?) {
        this.session = session
        deviceRepository.saveSession(session)
    }

    companion object {
        val GRACE_PERIOD = 30.seconds

        /** How long to wait before trying a failed turn-on or turn-off once more. */
        val RETRY_DELAY = 5.seconds

        /** How long a test waits before it switches the hotspot, so that the phone can be locked. */
        val TEST_DELAY = 10.seconds
    }
}
