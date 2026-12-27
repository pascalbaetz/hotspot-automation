package dev.pbaetz.hotspotautomation.ui.reminders

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.MomentKind
import dev.pbaetz.hotspotautomation.data.Period
import dev.pbaetz.hotspotautomation.data.Reminder
import dev.pbaetz.hotspotautomation.data.ReminderDetails
import dev.pbaetz.hotspotautomation.data.kind
import dev.pbaetz.hotspotautomation.data.timeOfDay
import dev.pbaetz.hotspotautomation.domain.Reminders
import dev.pbaetz.hotspotautomation.ui.rememberPhoneFormat
import dev.pbaetz.hotspotautomation.ui.timeFormatter
import dev.pbaetz.hotspotautomation.ui.uses24Hours
import java.time.LocalTime
import kotlinx.coroutines.launch

/** Edits the [reminder], or adds a new one if it is null. Closes itself after saving or deleting. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderSheet(
    reminder: Reminder?,
    onSave: (ReminderDetails) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        )
    val scope = rememberCoroutineScope()
    val initial = reminder?.details ?: Reminders.NEW
    val name = rememberTextFieldState(initial.name)
    var period by rememberSaveable { mutableStateOf(initial.period) }
    val windowDays = rememberTextFieldState(initial.windowDays.toString())
    var momentKind by rememberSaveable { mutableStateOf(initial.moment.kind) }
    // Kept while another Moment is chosen, in case the user returns to it.
    var time by rememberSaveable { mutableStateOf(initial.moment.timeOfDay ?: Reminders.DEFAULT_TIME) }
    // Without a number, no number of days is valid.
    val details = ReminderDetails(
        name = name.text.toString(),
        period = period,
        windowDays = windowDays.text.toString().toIntOrNull() ?: 0,
        moment = momentKind.at(time)
    )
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
            PeriodChoice(
                chosen = period,
                onChoose = {
                    if (it != period) windowDays.setTextAndPlaceCursorAtEnd("${Reminders.defaultWindowDays(it)}")
                    period = it
                }
            )
            MomentChoice(chosen = momentKind, time = time, onChoose = { momentKind = it }, onChooseTime = { time = it })
            WindowDaysField(windowDays, details)
            Button(
                onClick = { closeAndThen { onSave(details) } },
                modifier = Modifier.fillMaxWidth(),
                enabled = !closing && Reminders.isValid(details)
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

/** Explains getting in and out, and offers to change the [time] of day instead if that is chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MomentChoice(
    chosen: MomentKind,
    time: LocalTime,
    onChoose: (MomentKind) -> Unit,
    onChooseTime: (LocalTime) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.reminder_moment), style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            MomentKind.entries.forEachIndexed { index, kind ->
                SegmentedButton(
                    selected = kind == chosen,
                    onClick = { onChoose(kind) },
                    shape = SegmentedButtonDefaults.itemShape(index, MomentKind.entries.size)
                ) { Text(stringResource(kind.title)) }
            }
        }
        when (chosen) {
            MomentKind.GettingIn -> ConnectionExplanation(R.string.reminder_getting_in_explanation)
            MomentKind.GettingOut -> ConnectionExplanation(R.string.reminder_getting_out_explanation)
            MomentKind.TimeOfDay -> TimeChoice(time, onChooseTime)
        }
    }
}

/** The [text] names the time at which the Reminder notifies on the last day. */
@Composable
private fun ConnectionExplanation(@StringRes text: Int, modifier: Modifier = Modifier) {
    val timeFormat = rememberPhoneFormat(::timeFormatter)
    Text(
        text = stringResource(text, timeFormat.format(Reminders.LAST_DAY_TIME)),
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall
    )
}

/** Together with its label and suffix, it reads like "Remind me in the last 7 days of the month". */
@Composable
private fun WindowDaysField(state: TextFieldState, details: ReminderDetails, modifier: Modifier = Modifier) {
    OutlinedTextField(
        state = state,
        modifier = modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.reminder_window)) },
        suffix = { Text(pluralStringResource(details.period.windowUnit, details.windowDays)) },
        supportingText = {
            Text(stringResource(R.string.reminder_window_range, Reminders.maxWindowDays(details.period)))
        },
        isError = !Reminders.isValidWindow(details.period, details.windowDays),
        inputTransformation = DigitsOnly,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        lineLimits = TextFieldLineLimits.SingleLine
    )
}

/** Three are enough for the days of a year. */
private val DigitsOnly = InputTransformation.maxLength(3).then {
    if (!asCharSequence().all(Char::isDigit)) revertAllChanges()
}

@Composable
private fun TimeChoice(time: LocalTime, onChoose: (LocalTime) -> Unit, modifier: Modifier = Modifier) {
    val timeFormat = rememberPhoneFormat(::timeFormatter)
    var choosing by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { choosing = true }, modifier = modifier.fillMaxWidth()) {
        Text(stringResource(R.string.reminder_time_about, timeFormat.format(time)))
    }
    if (choosing) {
        TimeDialog(
            time = time,
            onChoose = {
                choosing = false
                onChoose(it)
            },
            onDismiss = { choosing = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(time: LocalTime, onChoose: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(
        initialHour = time.hour,
        initialMinute = time.minute,
        is24Hour = rememberPhoneFormat(::uses24Hours)
    )
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    TimePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onChoose(LocalTime.of(state.hour, state.minute)) }) {
                Text(stringResource(R.string.ok))
            }
        },
        title = { Text(stringResource(R.string.reminder_time), modifier = Modifier.padding(bottom = 16.dp)) },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    ) {
        // The clock face does not fit on a phone held sideways.
        if (windowHeight > ClockFaceMinHeight) TimePicker(state) else TimeInput(state)
    }
}

private val ClockFaceMinHeight = 500.dp

private val Period.windowUnit: Int
    get() = when (this) {
        Period.Week -> R.plurals.reminder_window_week
        Period.Month -> R.plurals.reminder_window_month
        Period.Year -> R.plurals.reminder_window_year
    }

private val Period.title: Int
    get() = when (this) {
        Period.Week -> R.string.period_week
        Period.Month -> R.string.period_month
        Period.Year -> R.string.period_year
    }

private val MomentKind.title: Int
    get() = when (this) {
        MomentKind.GettingIn -> R.string.moment_getting_in
        MomentKind.GettingOut -> R.string.moment_getting_out
        MomentKind.TimeOfDay -> R.string.reminder_time
    }
