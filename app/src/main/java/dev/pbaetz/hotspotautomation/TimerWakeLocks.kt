package dev.pbaetz.hotspotautomation

import android.content.Context
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.di.ApplicationScope
import dev.pbaetz.hotspotautomation.domain.HotspotAutomation
import dev.pbaetz.hotspotautomation.domain.Reminders
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Keeps the CPU awake while the Grace Period runs, a second attempt to switch the hotspot waits, or a
 * test waits for the phone to be locked, and until a disconnect counts as getting out.
 * Otherwise a locked phone may sleep through their end, and the hotspot stays on, or a Reminder does
 * not notify, long after the Trigger Device has gone.
 */
@Singleton
class TimerWakeLocks @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val automation: HotspotAutomation,
    private val reminders: Reminders,
    @param:ApplicationScope private val scope: CoroutineScope
) {
    fun start() {
        hold("gracePeriod", automation.keepAwake, AUTOMATION_TIMEOUT)
        hold("gettingOut", reminders.keepAwake, REMINDERS_TIMEOUT)
    }

    private fun hold(name: String, keepAwake: StateFlow<Boolean>, timeout: Duration) {
        val wakeLock = context.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HotspotAutomation:$name")
            .apply { setReferenceCounted(false) }
        scope.launch {
            keepAwake.collect { running ->
                when {
                    running -> wakeLock.acquire(timeout.inWholeMilliseconds)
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
        val AUTOMATION_TIMEOUT = HotspotAutomation.GRACE_PERIOD + HotspotAutomation.RETRY_DELAY + 60.seconds

        /** In case it is never released. */
        val REMINDERS_TIMEOUT = Reminders.GETTING_OUT_DELAY + 30.seconds
    }
}
