package dev.pbaetz.hotspotautomation.hotspot

import android.accessibilityservice.AccessibilityService
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import dagger.hilt.android.AndroidEntryPoint
import dev.pbaetz.hotspotautomation.data.SwitchFailure
import dev.pbaetz.hotspotautomation.domain.SwitchResult
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Switches the hotspot by tapping its tile in Quick Settings, also while the phone is locked with
 * the screen off. It never dismisses the lock screen, and turns the screen off again if it was off
 * before. Being enabled, it is bound by the system, which keeps the app process alive.
 */
@AndroidEntryPoint
class HotspotAccessibilityService : AccessibilityService() {
    @Inject lateinit var controller: AccessibilityHotspotController

    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val quickSettings = QuickSettings(this)

    @Suppress("DEPRECATION") // The alternative needs an activity on top of the lock screen.
    private val screenLock by lazy {
        power.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "HotspotAutomation:screen"
        ).apply { setReferenceCounted(false) }
    }

    override fun onServiceConnected() {
        controller.attach(this)
    }

    override fun onDestroy() {
        controller.detach(this)
        if (screenLock.isHeld) screenLock.release()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) = Unit

    override fun onInterrupt() = Unit

    /**
     * Taps the hotspot tile once, unless [tapNeeded] says otherwise just before the tap, and waits for
     * [awaitResult] to complete. Runs on the main thread.
     */
    internal suspend fun tapHotspotTile(tapNeeded: () -> Boolean, awaitResult: suspend () -> Unit): SwitchResult {
        val screenWasOn = power.isInteractive
        return try {
            val tap = if (screenWasOn || wakeScreen()) quickSettings.tapHotspotTile(tapNeeded) else TileTap.Failed
            when {
                tap == TileTap.TileNotFound -> SwitchResult.Failed(SwitchFailure.TileNotFound)

                tap == TileTap.Done && withTimeoutOrNull(RESULT_TIMEOUT) { awaitResult() } != null ->
                    SwitchResult.Switched

                else -> SwitchResult.Failed(SwitchFailure.NoResponse)
            }
        } finally {
            withContext(NonCancellable) { quickSettings.close() }
            if (screenLock.isHeld) screenLock.release()
            if (!screenWasOn && power.isInteractive) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }
    }

    private suspend fun wakeScreen(): Boolean {
        screenLock.acquire(SCREEN_LOCK_TIMEOUT.inWholeMilliseconds)
        val awake = waitUntil(WAKE_TIMEOUT) { power.isInteractive }
        delay(LOCK_SCREEN_SETTLE) // Let the lock screen settle before opening Quick Settings.
        return awake
    }

    private companion object {
        val SCREEN_LOCK_TIMEOUT = 60.seconds
        val WAKE_TIMEOUT = 3.seconds
        val LOCK_SCREEN_SETTLE = 500.milliseconds
        val RESULT_TIMEOUT = 15.seconds
    }
}
