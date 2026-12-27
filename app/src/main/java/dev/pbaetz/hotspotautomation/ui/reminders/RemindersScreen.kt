package dev.pbaetz.hotspotautomation.ui.reminders

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.Period
import dev.pbaetz.hotspotautomation.data.Reminder
import dev.pbaetz.hotspotautomation.domain.ListedReminder
import dev.pbaetz.hotspotautomation.domain.Reminders
import dev.pbaetz.hotspotautomation.ui.NotificationAccess
import dev.pbaetz.hotspotautomation.ui.NotificationsBlocked
import dev.pbaetz.hotspotautomation.ui.Page
import dev.pbaetz.hotspotautomation.ui.PageColumn
import dev.pbaetz.hotspotautomation.ui.PageList
import dev.pbaetz.hotspotautomation.ui.dateTimeFormatter
import dev.pbaetz.hotspotautomation.ui.phoneLocale
import dev.pbaetz.hotspotautomation.ui.rememberNotificationAccess
import dev.pbaetz.hotspotautomation.ui.rememberPhoneFormat
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The height of the button that adds a Reminder, and its distance to the end of the list. */
private val AddButtonSpace = 72.dp

@Composable
fun RemindersScreen(viewModel: RemindersViewModel, modifier: Modifier = Modifier) {
    val reminders by viewModel.list.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var editedId by rememberSaveable { mutableStateOf<Long?>(null) }
    val access = rememberNotificationAccess()
    // Also runs after the permission dialog closes and when the user returns from the settings.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    RemindersScreen(
        reminders = reminders,
        access = access,
        onAdd = { adding = true },
        onEdit = { editedId = it },
        onDoneChange = viewModel::setDone,
        onEnabledChange = viewModel::setEnabled,
        modifier = modifier
    )
    if (adding) {
        ReminderSheet(
            reminder = null,
            onSave = {
                viewModel.add(it)
                if (!access.allowed) access.requestPermission()
            },
            onDelete = {},
            onDismiss = { adding = false }
        )
    }
    reminders?.find { it.reminder.id == editedId }?.let { (reminder) ->
        ReminderSheet(
            reminder = reminder,
            onSave = {
                viewModel.edit(reminder.id, it)
                if (!access.allowed) access.requestPermission()
            },
            onDelete = { viewModel.delete(reminder.id) },
            onDismiss = { editedId = null }
        )
    }
}

@Composable
private fun RemindersScreen(
    reminders: List<ListedReminder>?,
    access: NotificationAccess,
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
            reminders == null -> Unit

            reminders.isEmpty() -> PageColumn(padding) {
                if (!access.allowed) RemindersBlocked(access)
                Text(stringResource(R.string.reminders_empty))
            }

            else -> ReminderList(reminders, access, onEdit, onDoneChange, onEnabledChange, padding)
        }
    }
}

@Composable
private fun RemindersBlocked(access: NotificationAccess, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        NotificationsBlocked(
            text = stringResource(R.string.reminders_blocked),
            access = access,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun ReminderList(
    reminders: List<ListedReminder>,
    access: NotificationAccess,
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
        items(reminders, key = { it.reminder.id }) { listed ->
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
                    text = stringResource(reminder.details.period.frequency),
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

private val Period.frequency: Int
    get() = when (this) {
        Period.Week -> R.string.reminder_once_a_week
        Period.Month -> R.string.reminder_once_a_month
        Period.Year -> R.string.reminder_once_a_year
    }

private fun previewReminder(id: Long, name: String, period: Period, lastDoneOn: LocalDate? = null) = Reminder(
    id = id,
    details = Reminders.NEW.copy(name = name, period = period),
    lastDoneOn = lastDoneOn
)

@Preview
@Composable
private fun RemindersPreview() {
    val charge = previewReminder(1, "Charge to 100%", Period.Month, LocalDate.parse("2026-11-28"))
    val wash = previewReminder(2, "Wash the car", Period.Week, LocalDate.parse("2026-12-27"))
    val tyres = previewReminder(3, "Check the tyres", Period.Year).copy(enabled = false)
    HotspotAutomationTheme {
        RemindersScreen(
            reminders = listOf(
                ListedReminder(charge, open = true, due = true),
                ListedReminder(wash, open = false, due = false),
                ListedReminder(tyres, open = true, due = false)
            ),
            access = NotificationAccess(allowed = false, requestPermission = {}, openSettings = null),
            onAdd = {},
            onEdit = {},
            onDoneChange = { _, _ -> },
            onEnabledChange = { _, _ -> }
        )
    }
}
