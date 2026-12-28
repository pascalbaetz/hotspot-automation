package dev.pbaetz.hotspotautomation.ui.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.Period
import dev.pbaetz.hotspotautomation.data.PeriodUnit
import dev.pbaetz.hotspotautomation.data.Reminder
import dev.pbaetz.hotspotautomation.data.ReminderDetails
import dev.pbaetz.hotspotautomation.domain.ListedReminder
import dev.pbaetz.hotspotautomation.domain.Prerequisite
import dev.pbaetz.hotspotautomation.notification.AndroidReminderNotifier
import dev.pbaetz.hotspotautomation.ui.NotificationAccess
import dev.pbaetz.hotspotautomation.ui.NotificationsBlocked
import dev.pbaetz.hotspotautomation.ui.Page
import dev.pbaetz.hotspotautomation.ui.PageColumn
import dev.pbaetz.hotspotautomation.ui.PageList
import dev.pbaetz.hotspotautomation.ui.dateTimeFormatter
import dev.pbaetz.hotspotautomation.ui.phoneLocale
import dev.pbaetz.hotspotautomation.ui.rememberNotificationAccess
import dev.pbaetz.hotspotautomation.ui.rememberPhoneFormat
import dev.pbaetz.hotspotautomation.ui.start.BluetoothPermissionRequest
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The height of the button that adds a Reminder, and its distance to the end of the list. */
private val AddButtonSpace = 72.dp

@Composable
fun RemindersScreen(viewModel: RemindersViewModel, onOpenStart: () -> Unit, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var editedId by rememberSaveable { mutableStateOf<Long?>(null) }
    val access = rememberNotificationAccess(AndroidReminderNotifier.CHANNEL)

    // Without the permission, the saved Reminder could not reach the user.
    fun savingWith(save: (ReminderDetails) -> Unit): (ReminderDetails) -> Unit = { details ->
        save(details)
        access.requestPermission?.invoke()
    }

    // Also runs after the permission dialog closes and when the user returns from the settings.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    RemindersScreen(
        uiState = uiState,
        access = access,
        onOpenStart = onOpenStart,
        onAdd = { adding = true },
        onEdit = { editedId = it },
        onDoneChange = viewModel::setDone,
        onEnabledChange = viewModel::setEnabled,
        modifier = modifier
    )
    if (adding) {
        ReminderSheet(
            reminder = null,
            onSave = savingWith(viewModel::add),
            onDelete = {},
            onDismiss = { adding = false }
        )
    }
    uiState?.reminders?.find { it.reminder.id == editedId }?.let { (reminder) ->
        ReminderSheet(
            reminder = reminder,
            onSave = savingWith { viewModel.edit(reminder.id, it) },
            onDelete = { viewModel.delete(reminder.id) },
            onDismiss = { editedId = null }
        )
    }
}

@Composable
private fun RemindersScreen(
    uiState: RemindersUiState?,
    access: NotificationAccess,
    onOpenStart: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onDoneChange: (Long, Boolean) -> Unit,
    onEnabledChange: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Page(
        title = { Text(stringResource(R.string.tab_reminders)) },
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.reminder_add))
            }
        }
    ) { padding ->
        when {
            uiState == null -> Unit

            uiState.reminders.isEmpty() -> PageColumn(padding) {
                if (!access.allowed) RemindersBlocked(access)
                if (uiState.missingPrerequisites.isNotEmpty()) {
                    GettingInAndOutUnnoticed(uiState.missingPrerequisites, onOpenStart)
                }
                Text(stringResource(R.string.reminders_empty))
            }

            else -> ReminderList(uiState, access, onOpenStart, onEdit, onDoneChange, onEnabledChange, padding)
        }
    }
}

@Composable
private fun RemindersBlocked(access: NotificationAccess, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        NotificationsBlocked(
            text = stringResource(
                if (access.requestPermission == null) R.string.reminders_channel_blocked else R.string.reminders_blocked
            ),
            access = access,
            modifier = Modifier.padding(16.dp)
        )
    }
}

/**
 * Says why the app does not notice that the user gets in or out, and what to do about it. The Trigger
 * Device is chosen on the Start page.
 */
@Composable
private fun GettingInAndOutUnnoticed(
    missing: List<Prerequisite>,
    onOpenStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.reminders_connection_unnoticed),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
            if (Prerequisite.BluetoothPermission in missing) BluetoothPermissionRequest()
            if (Prerequisite.TriggerDeviceChosen in missing) {
                Text(
                    text = stringResource(R.string.reminders_no_trigger_device),
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = onOpenStart) { Text(stringResource(R.string.trigger_device_choose)) }
            }
        }
    }
}

@Composable
private fun ReminderList(
    uiState: RemindersUiState,
    access: NotificationAccess,
    onOpenStart: () -> Unit,
    onEdit: (Long) -> Unit,
    onDoneChange: (Long, Boolean) -> Unit,
    onEnabledChange: (Long, Boolean) -> Unit,
    padding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val dateFormat = rememberPhoneFormat { dateTimeFormatter(phoneLocale(it), "dMMMMy") }
    val state = rememberLazyListState()
    // Otherwise the list would scroll along with its first visible Reminder when that one is marked as
    // done and moves to the end.
    SideEffect {
        if (!state.isScrollInProgress) {
            state.requestScrollToItem(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
        }
    }
    PageList(padding, modifier = modifier, state = state, endSpace = AddButtonSpace) {
        if (!access.allowed) item(key = "blocked") { RemindersBlocked(access, Modifier.animateItem()) }
        if (uiState.missingPrerequisites.isNotEmpty()) {
            item(key = "unnoticed") {
                GettingInAndOutUnnoticed(uiState.missingPrerequisites, onOpenStart, Modifier.animateItem())
            }
        }
        items(uiState.reminders, key = { it.reminder.id }) { listed ->
            ReminderCard(
                listed = listed,
                dateFormat = dateFormat,
                onEdit = { onEdit(listed.reminder.id) },
                onDoneChange = { onDoneChange(listed.reminder.id, it) },
                onEnabledChange = { onEnabledChange(listed.reminder.id, it) },
                modifier = Modifier.animateItem()
            )
        }
    }
}

/**
 * Ticked while the Reminder is done for the current Period. The switch turns its notifications off, and
 * a tap anywhere else opens it.
 */
@Composable
private fun ReminderCard(
    listed: ListedReminder,
    dateFormat: DateTimeFormatter,
    onEdit: () -> Unit,
    onDoneChange: (Boolean) -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val reminder = listed.reminder
    val period = reminder.details.period
    val markAsDone = stringResource(R.string.reminder_mark_as_done, reminder.details.name)
    val enabledTitle = stringResource(R.string.reminder_enabled, reminder.details.name)
    Card(onClick = onEdit, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 4.dp, top = 12.dp, end = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = !listed.open,
                onCheckedChange = onDoneChange,
                modifier = Modifier.semantics { contentDescription = markAsDone }
            )
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                Text(reminder.details.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text =
                        reminder.lastDoneOn?.let { stringResource(R.string.reminder_last_done, dateFormat.format(it)) }
                            ?: stringResource(R.string.reminder_never_done),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = pluralStringResource(period.unit.repetition, period.count, period.count),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Switch(
                checked = reminder.enabled,
                onCheckedChange = onEnabledChange,
                modifier = Modifier.padding(start = 8.dp).semantics { contentDescription = enabledTitle }
            )
        }
    }
}

private val PeriodUnit.repetition: Int
    get() = when (this) {
        PeriodUnit.Week -> R.plurals.reminder_every_weeks
        PeriodUnit.Month -> R.plurals.reminder_every_months
        PeriodUnit.Year -> R.plurals.reminder_every_years
    }

private fun previewReminder(id: Long, name: String, period: Period, lastDoneOn: LocalDate? = null) = Reminder(
    id = id,
    details = ReminderDetails.NEW.copy(name = name, period = period),
    firstPeriodOn = LocalDate.parse("2026-12-27"),
    lastDoneOn = lastDoneOn
)

@Preview
@Composable
private fun RemindersPreview() {
    val charge = previewReminder(1, "Charge to 100%", Period(1, PeriodUnit.Month), LocalDate.parse("2026-11-28"))
    val wash = previewReminder(2, "Wash the car", Period(2, PeriodUnit.Week), LocalDate.parse("2026-12-27"))
    val tyres = previewReminder(3, "Check the tyres", Period(1, PeriodUnit.Year)).copy(enabled = false)
    HotspotAutomationTheme {
        RemindersScreen(
            uiState = RemindersUiState(
                reminders = listOf(
                    ListedReminder(charge, open = true, due = true),
                    ListedReminder(wash, open = false, due = false),
                    ListedReminder(tyres, open = true, due = false)
                ),
                missingPrerequisites = listOf(Prerequisite.TriggerDeviceChosen)
            ),
            access = NotificationAccess(allowed = false, requestPermission = {}, openSettings = null),
            onOpenStart = {},
            onAdd = {},
            onEdit = {},
            onDoneChange = { _, _ -> },
            onEnabledChange = { _, _ -> }
        )
    }
}
