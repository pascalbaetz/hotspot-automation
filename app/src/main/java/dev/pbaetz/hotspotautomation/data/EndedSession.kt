package dev.pbaetz.hotspotautomation.data

import kotlin.time.Instant

/**
 * An entry of the Session History, identified by [startedAt].
 *
 * @property endedAt when the Automation ended the Session, which can be before [startedAt] if the
 *   phone's clock was set back in the meantime.
 */
data class EndedSession(
    val startedAt: Instant,
    val endedAt: Instant,
    val triggerDevice: Device,
    val outcome: SessionOutcome
)
