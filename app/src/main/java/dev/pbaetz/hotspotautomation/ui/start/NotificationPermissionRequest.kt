package dev.pbaetz.hotspotautomation.ui.start

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat

/**
 * Asks for the notification permission when the app opens, if the hotspot notifications are on.
 * Turning them on later asks on the Settings page.
 */
@Composable
fun NotificationPermissionRequest(notificationsEnabled: Boolean) {
    val context = LocalContext.current
    // The Settings page shows whether Android blocks the notifications, so the answer is not needed.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    // Not again on every rotation or return to this tab.
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (opened) return@LaunchedEffect
        opened = true
        if (notificationsEnabled && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
