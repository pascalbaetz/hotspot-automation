package dev.pbaetz.hotspotautomation.ui.sessionhistory

import androidx.annotation.StringRes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.SessionOutcome
import dev.pbaetz.hotspotautomation.data.failureReason

@get:StringRes
private val SessionOutcome.label: Int
    get() = when (this) {
        SessionOutcome.TurnedOn -> R.string.session_turned_on
        SessionOutcome.AlreadyOn -> R.string.session_already_on
        is SessionOutcome.TurningOnFailed -> R.string.session_turning_on_failed
        is SessionOutcome.TurningOffFailed -> R.string.session_turning_off_failed
    }

/** What a Session did with the hotspot, in a few words, without the reason of a failure. */
@Composable
fun SessionOutcomeText(outcome: SessionOutcome, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(outcome.label),
        modifier = modifier,
        color = if (outcome.failureReason == null) LocalContentColor.current else MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium
    )
}
