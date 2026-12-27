package dev.pbaetz.hotspotautomation

import android.content.BroadcastReceiver
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Android stops a receiver after 10 seconds. */
private val MAX_RECEIVER_TIME = 9.seconds

/**
 * Runs [handle] in [scope]. Keeps the process awake for that time, as far as Android allows; after
 * that, [handle] carries on without this protection.
 */
fun BroadcastReceiver.handleAsync(scope: CoroutineScope, handle: suspend () -> Unit) {
    val pending = goAsync()
    val handling = scope.launch { handle() }
    scope.launch {
        withTimeoutOrNull(MAX_RECEIVER_TIME) { handling.join() }
        pending.finish()
    }
}
