package dev.pbaetz.hotspotautomation.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.pbaetz.hotspotautomation.R

/** Whether Android lets the app show notifications, and how the user can change that. */
@Immutable
data class NotificationAccess(
    /** Covers the permission as well as notifications turned off in Android's settings. */
    val allowed: Boolean,
    val requestPermission: () -> Unit,
    /** Null as long as asking for the permission may still help. */
    val openSettings: (() -> Unit)?
)

/** Follows changes that the user makes in Android's settings. */
@Composable
fun rememberNotificationAccess(): NotificationAccess {
    val context = LocalContext.current
    val notificationManager = remember(context) { NotificationManagerCompat.from(context) }
    var allowed by remember { mutableStateOf(notificationManager.areNotificationsEnabled()) }
    // Also runs when the user returns from the settings.
    LifecycleResumeEffect(notificationManager) {
        allowed = notificationManager.areNotificationsEnabled()
        onPauseOrDispose {}
    }
    // After repeated denials, Android ignores further requests, and only the settings still help.
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = notificationManager.areNotificationsEnabled()
        denied = !granted
    }
    val openSettings = {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    }
    return NotificationAccess(
        allowed = allowed,
        requestPermission = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) },
        openSettings = if (denied) openSettings else null
    )
}

/** Says with [text] that Android blocks the notifications, and offers what [access] can do about it. */
@Composable
fun NotificationsBlocked(text: String, access: NotificationAccess, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        Button(onClick = access.requestPermission) {
            Text(stringResource(R.string.notifications_allow))
        }
        if (access.openSettings != null) {
            OutlinedButton(onClick = access.openSettings) {
                Text(stringResource(R.string.notifications_open_settings))
            }
        }
    }
}
