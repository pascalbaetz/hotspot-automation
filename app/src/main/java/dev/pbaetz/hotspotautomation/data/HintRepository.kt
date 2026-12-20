package dev.pbaetz.hotspotautomation.data

import kotlinx.coroutines.flow.Flow

/** Remembers which one-time hints the user has dismissed. */
interface HintRepository {
    /**
     * Whether the user has dismissed the hint that Android may turn the hotspot off by itself when no
     * device is connected to it.
     */
    val autoTurnOffHintDismissed: Flow<Boolean>

    suspend fun dismissAutoTurnOffHint()
}
