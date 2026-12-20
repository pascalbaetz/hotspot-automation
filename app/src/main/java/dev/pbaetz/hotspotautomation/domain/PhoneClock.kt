package dev.pbaetz.hotspotautomation.domain

import kotlin.time.Duration

/** The phone's notion of time, which unlike the wall clock the user cannot change. */
interface PhoneClock {
    /** Time since the phone started, including the time it was asleep. */
    fun sinceBoot(): Duration

    /** Changes with every restart of the phone. */
    fun bootCount(): Int
}
