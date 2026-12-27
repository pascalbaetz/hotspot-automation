package dev.pbaetz.hotspotautomation.data

import java.util.UUID
import kotlin.time.Instant

/**
 * An entry of the Session History.
 *
 * @property id the same as while the Session was [running][SessionRecord.id].
 * @property endedAt when the Automation ended the Session, which can be before [startedAt] if the
 *   phone's clock was set back in the meantime.
 */
data class EndedSession(
    val id: UUID,
    val startedAt: Instant,
    val endedAt: Instant,
    val triggerDevice: Device,
    val outcome: SessionOutcome
)
