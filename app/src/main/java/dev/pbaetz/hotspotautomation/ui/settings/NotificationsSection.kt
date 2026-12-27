package dev.pbaetz.hotspotautomation.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.ui.NotificationsBlocked
import dev.pbaetz.hotspotautomation.ui.SwitchRow
import dev.pbaetz.hotspotautomation.ui.rememberNotificationAccess

/**
 * Turns the hotspot notifications on or off. Turning them on asks for the notification permission if
 * it is missing, and while they are on, it shows when Android blocks them. The Automation works
 * either way.
 */
@Composable
fun NotificationsSection(enabled: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val access = rememberNotificationAccess()
    Card(modifier = modifier.fillMaxWidth()) {
        SwitchRow(
            title = stringResource(R.string.notifications_title),
            explanation = stringResource(R.string.notifications_explanation),
            checked = enabled,
            onChange = {
                onChange(it)
                if (it && !access.allowed) access.requestPermission()
            }
        )
        if (enabled && !access.allowed) {
            NotificationsBlocked(
                text = stringResource(R.string.notifications_blocked),
                access = access,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            )
        }
    }
}
