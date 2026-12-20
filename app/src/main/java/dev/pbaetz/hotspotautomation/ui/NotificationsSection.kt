package dev.pbaetz.hotspotautomation.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.pbaetz.hotspotautomation.R

/**
 * Turns all of the app's notifications on or off. While they are on, it asks for the notification
 * permission, and shows when Android blocks them. The Automation works either way.
 */
@Composable
fun NotificationsSection(enabled: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val notificationManager = remember(context) { NotificationManagerCompat.from(context) }
    // Covers the permission as well as notifications turned off in Android's settings.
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
    val requestPermission = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
    // Asked once when the screen opens, not again on every rotation.
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (enabled && !allowed && !asked) {
            asked = true
            requestPermission()
        }
    }
    Card(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .toggleable(value = enabled, role = Role.Switch, onValueChange = onChange)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.notifications_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.notifications_explanation), style = MaterialTheme.typography.bodyMedium)
            }
            // The whole row toggles, so the switch itself takes no clicks.
            Switch(checked = enabled, onCheckedChange = null)
        }
        if (enabled && !allowed) {
            NotificationsBlocked(
                onAllow = requestPermission,
                onOpenSettings = if (denied) {
                    {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    }
                } else {
                    null
                }
            )
        }
    }
}

/** [onOpenSettings] is null as long as asking for the permission may still help. */
@Composable
private fun NotificationsBlocked(onAllow: () -> Unit, onOpenSettings: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            stringResource(R.string.notifications_blocked),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
        Button(onClick = onAllow) {
            Text(stringResource(R.string.notifications_allow))
        }
        if (onOpenSettings != null) {
            OutlinedButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.notifications_open_settings))
            }
        }
    }
}
