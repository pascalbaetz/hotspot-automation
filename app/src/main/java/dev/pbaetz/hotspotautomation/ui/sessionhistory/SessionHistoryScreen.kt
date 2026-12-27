package dev.pbaetz.hotspotautomation.ui.sessionhistory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.EndedSession
import dev.pbaetz.hotspotautomation.data.SessionOutcome
import dev.pbaetz.hotspotautomation.data.SwitchFailure
import dev.pbaetz.hotspotautomation.data.failureReason
import dev.pbaetz.hotspotautomation.ui.Page
import dev.pbaetz.hotspotautomation.ui.PageColumn
import dev.pbaetz.hotspotautomation.ui.PageList
import dev.pbaetz.hotspotautomation.ui.start.explanation
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme
import java.util.UUID
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@Composable
fun SessionHistoryScreen(viewModel: SessionHistoryViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SessionHistoryScreen(
        uiState = uiState,
        onBack = onBack,
        onShowFailedOnly = viewModel::showFailedOnly,
        onShowTriggerDevice = viewModel::showTriggerDevice,
        onClear = viewModel::clear,
        modifier = modifier
    )
}

@Composable
private fun SessionHistoryScreen(
    uiState: SessionHistoryUiState?,
    onBack: () -> Unit,
    onShowFailedOnly: (Boolean) -> Unit,
    onShowTriggerDevice: (Device?) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Page(
        title = { Text(stringResource(R.string.session_history_title)) },
        modifier = modifier,
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
            }
        },
        actions = { if (uiState != null && !uiState.historyEmpty) ClearHistoryButton(onClear) }
    ) { padding ->
        when {
            uiState == null -> Unit

            uiState.historyEmpty -> PageColumn(padding) { Text(stringResource(R.string.session_history_empty)) }

            else -> SessionList(uiState.sessions, padding) {
                SessionFilters(
                    failedOnly = uiState.failedOnly,
                    triggerDevices = uiState.triggerDevices,
                    triggerDevice = uiState.triggerDevice,
                    onShowFailedOnly = onShowFailedOnly,
                    onShowTriggerDevice = onShowTriggerDevice
                )
            }
        }
    }
}

/**
 * The [filters], and below them the [sessions] under the day on which they started, in the order in
 * which they come.
 */
@Composable
private fun SessionList(sessions: List<EndedSession>, padding: PaddingValues, filters: @Composable () -> Unit) {
    val format = rememberSessionFormat()
    val days = remember(sessions, format) { sessions.groupBy(format::dayOf) }
    PageList(padding) {
        item(key = "filters", contentType = "filters") { filters() }
        if (sessions.isEmpty()) {
            item(key = "no match", contentType = "no match") { Text(stringResource(R.string.session_history_no_match)) }
        }
        days.forEach { (day, sessionsOfDay) ->
            item(key = day.toString(), contentType = "day") {
                Text(
                    text = format.day(day),
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall
                )
            }
            items(sessionsOfDay, key = { it.id.toString() }, contentType = { "session" }) {
                SessionCard(it, format)
            }
        }
    }
}

@Composable
private fun SessionCard(session: EndedSession, format: SessionFormat, modifier: Modifier = Modifier) {
    // Read out as one, so that every Session is a single stop for a screen reader.
    Card(modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = stringResource(
                        R.string.session_times,
                        format.time(session.startedAt),
                        format.time(session.endedAt)
                    ),
                    modifier = Modifier.weight(1f).alignByBaseline(),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = format.duration(session),
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Text(session.triggerDevice.name, style = MaterialTheme.typography.bodyMedium)
            SessionOutcomeText(session.outcome)
            session.outcome.failureReason?.let {
                Text(stringResource(it.explanation), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Preview
@Composable
private fun SessionHistoryPreview() {
    val car = Device("00:00:00:00:00:01", "Car")
    val start = Instant.parse("2026-12-27T08:00:00Z")
    HotspotAutomationTheme {
        SessionHistoryScreen(
            uiState = SessionHistoryUiState(
                sessions = listOf(
                    EndedSession(UUID.randomUUID(), start, start + 25.minutes, car, SessionOutcome.TurnedOn),
                    EndedSession(UUID.randomUUID(), start - 3.hours, start - 2.hours, car, SessionOutcome.AlreadyOn),
                    EndedSession(
                        UUID.randomUUID(),
                        start - 24.hours,
                        start - 23.hours,
                        car,
                        SessionOutcome.TurningOnFailed(SwitchFailure.TileNotFound)
                    )
                ),
                historyEmpty = false,
                failedOnly = false,
                triggerDevices = listOf(car, Device("00:00:00:00:00:02", "Headphones")),
                triggerDevice = null
            ),
            onBack = {},
            onShowFailedOnly = {},
            onShowTriggerDevice = {},
            onClear = {}
        )
    }
}
