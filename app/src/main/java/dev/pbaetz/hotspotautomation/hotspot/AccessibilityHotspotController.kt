package dev.pbaetz.hotspotautomation.hotspot

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.net.TetheringInterface
import android.net.TetheringManager
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.data.SwitchFailure
import dev.pbaetz.hotspotautomation.domain.HotspotController
import dev.pbaetz.hotspotautomation.domain.SwitchResult
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reads the hotspot state from the system's tethering callback, and switches the hotspot through
 * [HotspotAccessibilityService], which taps the hotspot tile in Quick Settings. See ADR 0001.
 */
@Singleton
class AccessibilityHotspotController @Inject constructor(@param:ApplicationContext context: Context) :
    HotspotController,
    QuickSettingsPanel {
    /** Null until the system has reported the state, which it does right after registration. */
    private val state = MutableStateFlow<Boolean?>(null)

    /**
     * Every change of [state]. Unlike [state], which only keeps the latest value, it does not lose a
     * quick off and on to a slow collector, so that the Automation notices a Release.
     */
    private val changes = MutableSharedFlow<Boolean>(
        replay = 1,
        extraBufferCapacity = CHANGES_BUFFER,
        // Should the buffer ever fill up, the oldest changes go, so that the latest state is never lost.
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val isOn: Flow<Boolean> = changes

    private val service = MutableStateFlow<HotspotAccessibilityService?>(null)

    /** Two taps on the tile at the same time would undo each other. */
    private val mutex = Mutex()

    init {
        val callback = object : TetheringManager.TetheringEventCallback {
            override fun onTetheredInterfacesChanged(interfaces: Set<TetheringInterface>) {
                val on = interfaces.any { it.type == TetheringManager.TETHERING_WIFI }
                // Also called when other kinds of tethering change.
                if (state.value != on) {
                    state.value = on
                    changes.tryEmit(on)
                }
            }
        }
        // Registered for the lifetime of the process, which this singleton shares.
        context.getSystemService(TetheringManager::class.java)
            .registerTetheringEventCallback(context.mainExecutor, callback)
    }

    override suspend fun turnOn() = switchTo(on = true)

    override suspend fun turnOff() = switchTo(on = false)

    override fun open() {
        service.value?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
    }

    internal fun attach(service: HotspotAccessibilityService) {
        this.service.value = service
    }

    internal fun detach(service: HotspotAccessibilityService) {
        this.service.compareAndSet(service, null)
    }

    private suspend fun switchTo(on: Boolean): SwitchResult = mutex.withLock {
        if (state.filterNotNull().first() == on) return SwitchResult.Switched
        // When a Bluetooth event has just started the process, the system may not have bound the
        // service yet. Without it, nothing can tap the tile.
        val service = withTimeoutOrNull(BIND_TIMEOUT) { service.filterNotNull().first() }
            ?: return SwitchResult.Failed(SwitchFailure.AccessibilityServiceNotRunning)
        withContext(Dispatchers.Main) {
            service.tapHotspotTile(
                // The hotspot may have changed while Quick Settings opened. A tap would then undo it.
                tapNeeded = { state.value != on },
                awaitResult = { state.first { it == on } }
            )
        }
    }

    private companion object {
        val BIND_TIMEOUT = 10.seconds

        /** Far more changes than happen while a collector catches up. */
        const val CHANGES_BUFFER = 16
    }
}
