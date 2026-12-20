package dev.pbaetz.hotspotautomation.hotspot

import android.content.Context
import android.net.TetheringInterface
import android.net.TetheringManager
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.domain.HotspotController
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Reads the hotspot state from the system's tethering callback, and switches the hotspot through
 * [HotspotAccessibilityService], which taps the hotspot tile in Quick Settings. See ADR 0001.
 */
@Singleton
class AccessibilityHotspotController @Inject constructor(@param:ApplicationContext context: Context) :
    HotspotController {
    /** Null until the system has reported the state, which it does right after registration. */
    private val state = MutableStateFlow<Boolean?>(null)
    override val isOn: Flow<Boolean> = state.filterNotNull()

    private val service = MutableStateFlow<HotspotAccessibilityService?>(null)

    /** Two taps on the tile at the same time would undo each other. */
    private val mutex = Mutex()

    init {
        val callback = object : TetheringManager.TetheringEventCallback {
            override fun onTetheredInterfacesChanged(interfaces: Set<TetheringInterface>) {
                state.value = interfaces.any { it.type == TetheringManager.TETHERING_WIFI }
            }
        }
        // Registered for the lifetime of the process, which this singleton shares.
        context.getSystemService(TetheringManager::class.java)
            .registerTetheringEventCallback(context.mainExecutor, callback)
    }

    override suspend fun turnOn() = switchTo(on = true)

    override suspend fun turnOff() = switchTo(on = false)

    internal fun attach(service: HotspotAccessibilityService) {
        this.service.value = service
    }

    internal fun detach(service: HotspotAccessibilityService) {
        this.service.compareAndSet(service, null)
    }

    private suspend fun switchTo(on: Boolean): Boolean = mutex.withLock {
        if (isOn.first() == on) return true
        // Without the enabled accessibility service, there is nothing that could tap the tile.
        val service = service.value ?: return false
        withContext(Dispatchers.Main) {
            service.tapHotspotTile(awaitResult = { state.first { it == on } })
        }
    }
}
