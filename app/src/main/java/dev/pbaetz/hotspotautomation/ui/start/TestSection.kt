package dev.pbaetz.hotspotautomation.ui.start

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.domain.HotspotTest
import dev.pbaetz.hotspotautomation.domain.TestResult

/**
 * The "Test now" button, which checks whether the hotspot can still be switched. Says beforehand
 * that a running hotspot is briefly interrupted, and shows the progress and the result.
 */
@Composable
fun TestSection(
    test: HotspotTest,
    availability: TestAvailability,
    onStartTest: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.test_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.test_explanation), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onStartTest, enabled = availability == TestAvailability.Available) {
                Text(stringResource(R.string.test_start))
            }
            when (availability) {
                TestAvailability.DuringSession -> Note(R.string.test_unavailable_session)
                TestAvailability.PrerequisiteMissing -> Note(R.string.test_unavailable_prerequisites)
                TestAvailability.Available, TestAvailability.TestRunning -> Unit
            }
            when (test) {
                HotspotTest.None -> Unit

                HotspotTest.Waiting -> Note(R.string.test_waiting)

                HotspotTest.Running -> Note(R.string.test_running)

                is HotspotTest.Finished -> when (val result = test.result) {
                    TestResult.Passed -> Note(R.string.test_passed, color = MaterialTheme.colorScheme.primary)

                    is TestResult.SwitchFailed -> {
                        Note(R.string.test_switch_failed, color = MaterialTheme.colorScheme.error)
                        SwitchFailureNote(result.reason, onOpenQuickSettings)
                    }

                    is TestResult.RestoreFailed -> {
                        Note(R.string.test_restore_failed, color = MaterialTheme.colorScheme.error)
                        SwitchFailureNote(result.reason, onOpenQuickSettings)
                    }

                    TestResult.Cancelled -> Note(R.string.test_cancelled)
                }
            }
        }
    }
}

@Composable
private fun Note(@StringRes text: Int, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    Text(stringResource(text), modifier = modifier, color = color, style = MaterialTheme.typography.bodyMedium)
}
