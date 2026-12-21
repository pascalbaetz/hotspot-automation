package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.SwitchFailure

/**
 * A trial run, started by the user, of switching the hotspot, to see whether that still works: after a delay that
 * leaves time to lock the phone, it switches the hotspot to the opposite state and back.
 */
sealed interface HotspotTest {
    /** No test has run since the app started. */
    data object None : HotspotTest

    /** Waits so that the phone can be locked. */
    data object Waiting : HotspotTest

    /** Switches the hotspot and back. */
    data object Running : HotspotTest

    data class Finished(val result: TestResult) : HotspotTest
}

sealed interface TestResult {
    /** The hotspot was switched and is back in its original state. */
    data object Passed : TestResult

    /** The hotspot could not be switched, for [reason]. It is in its original state. */
    data class SwitchFailed(val reason: SwitchFailure) : TestResult

    /** The hotspot was switched, but could not be switched back, for [reason]. */
    data class RestoreFailed(val reason: SwitchFailure) : TestResult

    /** The Trigger Device connected before the test began, and the Session took precedence. */
    data object Cancelled : TestResult
}
