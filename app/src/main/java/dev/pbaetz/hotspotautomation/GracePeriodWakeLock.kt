package dev.pbaetz.hotspotautomation

import android.content.Context
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.di.ApplicationScope
import dev.pbaetz.hotspotautomation.domain.HotspotAutomation
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Keeps the CPU awake while the Grace Period runs, a second attempt to switch the hotspot waits, or a
 * test waits for the phone to be locked.
 * Otherwise a locked phone may sleep through their end, and the hotspot stays on long after the
 * Trigger Device has gone.
 */
@Singleton
class GracePeriodWakeLock @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val automation: HotspotAutomation,
    @param:ApplicationScope private val scope: CoroutineScope
) {
    fun start() {
        val wakeLock = context.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HotspotAutomation:gracePeriod")
            .apply { setReferenceCounted(false) }
        scope.launch {
            automation.keepAwake.collect { running ->
                when {
                    running -> wakeLock.acquire(TIMEOUT.inWholeMilliseconds)
                    wakeLock.isHeld -> wakeLock.release()
                }
            }
        }
    }

    private companion object {
        /**
         * In case it is never released. Long enough to turn the hotspot off after the Grace Period,
         * also at the second attempt: the wake lock is held from one straight into the other.
         */
        val TIMEOUT = HotspotAutomation.GRACE_PERIOD + HotspotAutomation.RETRY_DELAY + 60.seconds
    }
}
