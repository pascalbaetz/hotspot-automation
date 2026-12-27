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
import dev.pbaetz.hotspotautomation.notification.isChannelBlocked

/** Whether Android lets the app show certain notifications, and how the user can change that. */
@Immutable
data class NotificationAccess(
    /** Covers the permission as well as notifications or their channel turned off in Android's settings. */
    val allowed: Boolean,
    /** Null unless Android blocks all of the app's notifications, because it changes nothing else. */
    val requestPermission: (() -> Unit)?,
    /** Null as long as asking for the permission may still help, and while the notifications are allowed. */
    val openSettings: (() -> Unit)?
)

/**
 * Follows changes that the user makes in Android's settings. With a [channel], the notifications are
 * only allowed if the user has not turned that one off either.
 */
@Composable
fun rememberNotificationAccess(channel: String? = null): NotificationAccess {
    val context = LocalContext.current
    val notificationManager = remember(context) { NotificationManagerCompat.from(context) }
    fun isChannelBlocked() = channel != null && notificationManager.isChannelBlocked(channel)
    var appAllowed by remember { mutableStateOf(notificationManager.areNotificationsEnabled()) }
    var channelBlocked by remember { mutableStateOf(isChannelBlocked()) }
    // Also runs when the user returns from the settings.
    LifecycleResumeEffect(notificationManager, channel) {
        appAllowed = notificationManager.areNotificationsEnabled()
        channelBlocked = isChannelBlocked()
        onPauseOrDispose {}
    }
    // After repeated denials, Android ignores further requests, and only the settings still help.
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        appAllowed = notificationManager.areNotificationsEnabled()
        denied = !granted
    }
    val openSettings = {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    }
    val openChannelSettings = {
        context.startActivity(
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, channel)
        )
    }
    val requestPermission = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
    return NotificationAccess(
        allowed = appAllowed && !channelBlocked,
        requestPermission = if (appAllowed) null else requestPermission,
        openSettings = when {
            !appAllowed -> if (denied) openSettings else null
            channelBlocked -> openChannelSettings
            else -> null
        }
    )
}

/** Says with [text] that Android blocks the notifications, and offers what [access] can do about it. */
@Composable
fun NotificationsBlocked(text: String, access: NotificationAccess, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        if (access.requestPermission != null) {
            Button(onClick = access.requestPermission) {
                Text(stringResource(R.string.notifications_allow))
            }
        }
        if (access.openSettings != null) {
            OutlinedButton(onClick = access.openSettings) {
                Text(stringResource(R.string.notifications_open_settings))
            }
        }
    }
}
