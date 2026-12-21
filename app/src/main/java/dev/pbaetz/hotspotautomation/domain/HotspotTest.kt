package dev.pbaetz.hotspotautomation.domain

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

enum class TestResult {
    /** The hotspot was switched and is back in its original state. */
    Passed,

    /** The hotspot could not be switched. It is in its original state. */
    SwitchFailed,

    /** The hotspot was switched, but could not be switched back. */
    RestoreFailed,

    /** The Trigger Device connected before the test began, and the Session took precedence. */
    Cancelled
}
