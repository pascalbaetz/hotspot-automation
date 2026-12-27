package dev.pbaetz.hotspotautomation.ui.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.Period
import dev.pbaetz.hotspotautomation.data.Reminder
import dev.pbaetz.hotspotautomation.domain.Reminders
import kotlinx.coroutines.launch

/** Edits the [reminder], or adds a new one if it is null. Closes itself after saving or deleting. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderSheet(
    reminder: Reminder?,
    onSave: (name: String, period: Period) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        )
    val scope = rememberCoroutineScope()
    val name = rememberTextFieldState(reminder?.name.orEmpty())
    var period by rememberSaveable { mutableStateOf(reminder?.period ?: Period.Month) }
    // A second tap while the sheet slides out must not save again.
    var closing by remember { mutableStateOf(false) }

    // The change waits until the sheet is gone, which would vanish at once together with a deleted Reminder.
    fun closeAndThen(change: () -> Unit) {
        closing = true
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            change()
            onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SheetTitle(
                adding = reminder == null,
                deleteEnabled = !closing,
                onDelete = { closeAndThen(onDelete) }
            )
            NameField(name, focusAtFirst = reminder == null)
            PeriodChoice(period, onChoose = { period = it })
            Button(
                onClick = {
                    val newName = name.text.toString()
                    closeAndThen { onSave(newName, period) }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !closing && Reminders.isValidName(name.text)
            ) { Text(stringResource(R.string.save)) }
        }
    }
}

@Composable
private fun SheetTitle(adding: Boolean, deleteEnabled: Boolean, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(if (adding) R.string.reminder_add else R.string.reminder_edit),
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge
        )
        if (!adding) {
            IconButton(onClick = onDelete, enabled = deleteEnabled) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.reminder_delete)
                )
            }
        }
    }
}

@Composable
private fun NameField(state: TextFieldState, focusAtFirst: Boolean, modifier: Modifier = Modifier) {
    val focusRequester = remember { FocusRequester() }
    // Saved, so that turning the phone does not bring back a keyboard the user has closed.
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (focusAtFirst && !focused) focusRequester.requestFocus()
        focused = true
    }
    OutlinedTextField(
        state = state,
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester),
        label = { Text(stringResource(R.string.reminder_name)) },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done
        ),
        lineLimits = TextFieldLineLimits.SingleLine
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodChoice(chosen: Period, onChoose: (Period) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.reminder_period), style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            Period.entries.forEachIndexed { index, period ->
                SegmentedButton(
                    selected = period == chosen,
                    onClick = { onChoose(period) },
                    shape = SegmentedButtonDefaults.itemShape(index, Period.entries.size)
                ) { Text(stringResource(period.title)) }
            }
        }
    }
}

private val Period.title: Int
    get() = when (this) {
        Period.Week -> R.string.period_week
        Period.Month -> R.string.period_month
        Period.Year -> R.string.period_year
    }
