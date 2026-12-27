package dev.pbaetz.hotspotautomation.domain

import kotlin.time.Duration
import kotlin.time.Instant

/** The phone's notion of time. */
interface PhoneClock {
    /** The time of day and date. Not for measuring durations, because the user can change it at any time. */
    fun now(): Instant

    /** Time since the phone started, including the time it was asleep. The user cannot change it. */
    fun sinceBoot(): Duration

    /** Changes with every restart of the phone. */
    fun bootCount(): Int
}
