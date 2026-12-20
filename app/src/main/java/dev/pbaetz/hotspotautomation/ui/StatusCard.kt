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
import dev.pbaetz.hotspotautomation.domain.AutomationStatus

/** Shows whether a Session is running. */
@Composable
fun StatusCard(status: AutomationStatus, modifier: Modifier = Modifier) {
    val inSession = status == AutomationStatus.InSession
    val colors = if (inSession) {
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
                text = stringResource(if (inSession) R.string.status_in_session else R.string.status_no_session),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(
                    if (inSession) R.string.status_in_session_explanation else R.string.status_no_session_explanation
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
