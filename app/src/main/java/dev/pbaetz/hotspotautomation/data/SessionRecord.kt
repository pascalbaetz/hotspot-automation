package dev.pbaetz.hotspotautomation.data

import kotlin.time.Duration
import kotlin.time.Instant

/**
 * A running Session as it is persisted, so that it survives a restart of the app process.
 *
 * @property bootCount the phone's boot count when the Session started. A different one means that
 *   the phone has restarted since, which ends the Session.
 * @property disconnectedAt when the Trigger Device disconnected, as time since the phone started, or
 *   null while it is connected. The Grace Period runs from here.
 * @property startedAt when the Session started, or null if version 0.1.0 started it, which did not
 *   keep the time. Such a Session does not become part of the Session History.
 * @property outcome what the Session has done with the hotspot so far. Null along with [startedAt].
 */
data class SessionRecord(
    val bootCount: Int,
    val triggerDeviceAddress: String,
    val ownership: HotspotOwnership,
    val disconnectedAt: Duration?,
    val startedAt: Instant?,
    val outcome: SessionOutcome?
)

/** How the Automation relates to the hotspot during a Session. */
enum class HotspotOwnership {
    /** The hotspot was already on when the Session started, or turning it on failed. */
    NotOwned,

    /** An Owned Hotspot: it is turned off when the Session ends. */
    Owned,

    /** The Automation leaves the hotspot alone until the next Session. */
    Released
}
