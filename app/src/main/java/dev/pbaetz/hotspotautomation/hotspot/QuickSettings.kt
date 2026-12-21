package dev.pbaetz.hotspotautomation.hotspot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.GestureResultCallback
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Finds and taps the hotspot tile in System UI's Quick Settings. Depends on System UI's internals,
 * as found by the prototype in issue #2, and may break with an Android update.
 */
internal class QuickSettings(private val service: AccessibilityService) {
    /**
     * Opens Quick Settings and taps the hotspot tile once, unless [tapNeeded] returns false just
     * before the tap.
     */
    suspend fun tapHotspotTile(tapNeeded: () -> Boolean): TileTap {
        val tile = openAndFindTile(hotspotTileLabel())
            ?.selfAndAncestors()
            ?.firstOrNull { it.isClickable }
            ?: return TileTap.TileNotFound
        delay(TILE_ANIMATION) // Let the animation finish, so that the tile's position is final.
        // Nothing suspends between the check and dispatching the tap.
        val tapped = tile.refresh() && (!tapNeeded() || tap(tile))
        return if (tapped) TileTap.Done else TileTap.Failed
    }

    suspend fun close() {
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        if (!waitUntil(CLOSE_TIMEOUT) { !isOpen() }) {
            // On the lock screen, Android 17 ignores the action above.
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            waitUntil(CLOSE_TIMEOUT) { !isOpen() }
        }
    }

    private suspend fun openAndFindTile(label: String): AccessibilityNodeInfo? {
        var tile: AccessibilityNodeInfo? = null
        var attempts = 0
        while (tile == null && attempts < OPEN_ATTEMPTS) {
            attempts++
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            waitUntil(OPEN_TIMEOUT) { findTile(label) != null }
            tile = findTile(label) ?: findTileOnOtherPages(label)
        }
        return tile
    }

    /** Quick Settings remembers its page, so this looks in both directions. */
    private suspend fun findTileOnOtherPages(label: String): AccessibilityNodeInfo? {
        for (direction in listOf(AccessibilityAction.ACTION_PAGE_RIGHT, AccessibilityAction.ACTION_PAGE_LEFT)) {
            var pages = 0
            while (pages < MAX_PAGES && turnPage(direction)) {
                pages++
                findTile(label)?.let { return it }
            }
        }
        return null
    }

    private suspend fun turnPage(direction: AccessibilityAction): Boolean {
        val pager = systemUiNodes().firstOrNull { node -> direction in node.actionList }
        val turned = pager?.performAction(direction.id) == true
        if (turned) delay(PAGE_ANIMATION)
        return turned
    }

    /** The tile's label in the system language, so that the search does not depend on it. */
    private fun hotspotTileLabel(): String = runCatching {
        val resources = service.packageManager.getResourcesForApplication(SYSTEM_UI)

        @Suppress("DiscouragedApi") // System UI's resources have no generated IDs for other apps.
        val id = resources.getIdentifier("quick_settings_hotspot_label", "string", SYSTEM_UI)
        resources.getString(id)
    }.getOrDefault("Hotspot")

    private fun findTile(label: String): AccessibilityNodeInfo? = systemUiNodes()
        .filter { node ->
            node.isVisibleToUser &&
                listOfNotNull(node.text, node.contentDescription).any { text ->
                    text.toString().equals(label, ignoreCase = true) || text.startsWith("$label,", ignoreCase = true)
                }
        }
        // While the hotspot is on, its status icon above the tiles has the same description, and a
        // notification can have the same text. Only accept the tile (qs_tile_large on Android 17).
        .firstOrNull { match -> match.selfAndAncestors().any { it.isTile() } }

    /**
     * Uses a touch gesture instead of ACTION_CLICK. On the lock screen, System UI drops clicks that
     * look accidental, and ACTION_CLICK had no effect there.
     */
    private suspend fun tap(node: AccessibilityNodeInfo): Boolean {
        val bounds = Rect().also(node::getBoundsInScreen)
        val path = Path().apply { moveTo(bounds.exactCenterX(), bounds.exactCenterY()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, TAP_DURATION.inWholeMilliseconds))
            .build()
        return suspendCancellableCoroutine { continuation ->
            val callback = object : GestureResultCallback() {
                override fun onCompleted(gesture: GestureDescription) = continuation.resume(true)

                override fun onCancelled(gesture: GestureDescription) = continuation.resume(false)
            }
            if (!service.dispatchGesture(gesture, callback, null)) continuation.resume(false)
        }
    }

    private fun isOpen() = systemUiNodes().any { it.isVisibleToUser && it.isTile() }

    private fun systemUiNodes(): Sequence<AccessibilityNodeInfo> {
        service.clearCache()
        return service.windows.asSequence()
            .mapNotNull { it.root }
            .filter { it.packageName == SYSTEM_UI }
            .flatMap { it.selfAndDescendants() }
    }

    private companion object {
        const val SYSTEM_UI = "com.android.systemui"
        const val OPEN_ATTEMPTS = 3
        const val MAX_PAGES = 6
        val OPEN_TIMEOUT = 1500.milliseconds
        val PAGE_ANIMATION = 700.milliseconds
        val TILE_ANIMATION = 300.milliseconds
        val TAP_DURATION = 60.milliseconds
        val CLOSE_TIMEOUT = 1500.milliseconds
    }
}

internal enum class TileTap {
    /** Tapped, or no tap was needed. */
    Done,

    /** Quick Settings opened, but the hotspot tile is not among the active tiles. */
    TileNotFound,

    /** The tile was found, but the tap could not be dispatched. */
    Failed
}

internal suspend fun waitUntil(timeout: Duration, condition: () -> Boolean): Boolean = withTimeoutOrNull(timeout) {
    while (!condition()) delay(100.milliseconds)
    true
} ?: false

private fun AccessibilityNodeInfo.isTile() = "qs_tile" in viewIdResourceName.orEmpty()

private fun AccessibilityNodeInfo.selfAndAncestors() = generateSequence(this) { it.parent }

private fun AccessibilityNodeInfo.selfAndDescendants(): Sequence<AccessibilityNodeInfo> = sequence {
    yield(this@selfAndDescendants)
    for (i in 0 until childCount) getChild(i)?.let { yieldAll(it.selfAndDescendants()) }
}
