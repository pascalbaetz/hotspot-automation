package dev.pbaetz.hotspotautomation.ui.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.FailedToggle
import dev.pbaetz.hotspotautomation.data.Toggle
import dev.pbaetz.hotspotautomation.domain.Prerequisite

/**
 * Shows whether the Automation is ready, blocked, paused or in a Session, every missing prerequisite
 * with a way to fix it, and what the Automation last failed to do.
 */
@Composable
fun StatusCard(
    status: ShownStatus,
    missing: List<Prerequisite>,
    lastFailedToggle: FailedToggle?,
    fixes: PrerequisiteFixes,
    onOpenQuickSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (title, explanation) = when (status) {
        ShownStatus.Ready -> R.string.status_ready to R.string.status_ready_explanation
        ShownStatus.Blocked -> R.string.status_blocked to R.string.status_blocked_explanation
        ShownStatus.InSession -> R.string.status_in_session to R.string.status_in_session_explanation
        ShownStatus.Released -> R.string.status_released to R.string.status_released_explanation
        ShownStatus.Paused -> R.string.status_paused to R.string.status_paused_explanation
    }
    val colors = when (status) {
        ShownStatus.InSession, ShownStatus.Released -> CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )

        ShownStatus.Blocked -> CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )

        ShownStatus.Ready, ShownStatus.Paused -> CardDefaults.cardColors()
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
            if (lastFailedToggle != null) FailedToggleNote(lastFailedToggle, onOpenQuickSettings)
            if (missing.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                MissingPrerequisites(missing, fixes)
            }
        }
    }
}

@Composable
private fun FailedToggleNote(failed: FailedToggle, onOpenQuickSettings: () -> Unit, modifier: Modifier = Modifier) {
    val text = when (failed.toggle) {
        Toggle.TurnOn -> R.string.status_turning_on_failed
        Toggle.TurnOff -> R.string.status_turning_off_failed
    }
    Column(modifier = modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(text),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium
        )
        SwitchFailureNote(failed.reason, onOpenQuickSettings)
    }
}
