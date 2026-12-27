package dev.pbaetz.hotspotautomation.ui.start

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.EndedSession
import dev.pbaetz.hotspotautomation.ui.sessionhistory.SessionOutcomeText
import dev.pbaetz.hotspotautomation.ui.sessionhistory.rememberSessionFormat

/**
 * Shows when the [lastSession] ran and whether it worked. Tapping it opens the Session History, which
 * also has the reason of a failure.
 */
@Composable
fun LastSessionCard(lastSession: EndedSession?, onOpenHistory: () -> Unit, modifier: Modifier = Modifier) {
    val format = rememberSessionFormat()
    Card(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .clickable(
                    onClickLabel = stringResource(R.string.session_history_open),
                    role = Role.Button,
                    onClick = onOpenHistory
                )
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.last_session_title), style = MaterialTheme.typography.labelLarge)
                if (lastSession == null) {
                    Text(stringResource(R.string.last_session_none), style = MaterialTheme.typography.titleLarge)
                } else {
                    Text(
                        text = stringResource(
                            R.string.last_session_time,
                            format.shortDay(format.dayOf(lastSession)),
                            format.time(lastSession.startedAt),
                            format.time(lastSession.endedAt)
                        ),
                        style = MaterialTheme.typography.titleLarge
                    )
                    SessionOutcomeText(lastSession.outcome)
                }
            }
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
        }
    }
}
