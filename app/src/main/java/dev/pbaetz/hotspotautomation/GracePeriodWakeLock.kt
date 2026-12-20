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
 * Keeps the CPU awake while the Grace Period runs. Otherwise a locked phone may sleep through its
 * end, and the hotspot stays on long after the Trigger Device has gone.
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
            automation.gracePeriodRunning.collect { running ->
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
         * including a second attempt after [HotspotAutomation.RETRY_DELAY].
         */
        val TIMEOUT = HotspotAutomation.GRACE_PERIOD + HotspotAutomation.RETRY_DELAY + 60.seconds
    }
}
