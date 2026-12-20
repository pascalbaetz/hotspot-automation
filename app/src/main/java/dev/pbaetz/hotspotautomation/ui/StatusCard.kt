package dev.pbaetz.hotspotautomation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.FailedToggle
import dev.pbaetz.hotspotautomation.domain.AutomationStatus

/**
 * Shows whether the Automation is paused, whether a Session is running, whether it has released the
 * hotspot, and what it last failed to do.
 */
@Composable
fun StatusCard(status: AutomationStatus, lastFailedToggle: FailedToggle?, modifier: Modifier = Modifier) {
    val (title, explanation) = when (status) {
        AutomationStatus.NoSession -> R.string.status_no_session to R.string.status_no_session_explanation
        AutomationStatus.InSession -> R.string.status_in_session to R.string.status_in_session_explanation
        AutomationStatus.Released -> R.string.status_released to R.string.status_released_explanation
        AutomationStatus.Paused -> R.string.status_paused to R.string.status_paused_explanation
    }
    val colors = if (status == AutomationStatus.InSession || status == AutomationStatus.Released) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    } else {
        CardDefaults.cardColors()
    }
    Card(modifier = modifier.fillMaxWidth(), colors = colors) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.status_title), style = MaterialTheme.typography.labelLarge)
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(explanation),
                style = MaterialTheme.typography.bodyMedium
            )
            if (lastFailedToggle != null) FailedToggleNote(lastFailedToggle)
        }
    }
}

@Composable
private fun FailedToggleNote(toggle: FailedToggle) {
    val text = when (toggle) {
        FailedToggle.TurnOn -> R.string.status_turning_on_failed
        FailedToggle.TurnOff -> R.string.status_turning_off_failed
    }
    Text(
        text = stringResource(text),
        modifier = Modifier.padding(top = 8.dp),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium
    )
}
