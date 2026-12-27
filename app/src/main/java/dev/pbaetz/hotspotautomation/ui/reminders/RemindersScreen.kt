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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.Period
import dev.pbaetz.hotspotautomation.data.Reminder
import dev.pbaetz.hotspotautomation.domain.ListedReminder
import dev.pbaetz.hotspotautomation.ui.Page
import dev.pbaetz.hotspotautomation.ui.PageColumn
import dev.pbaetz.hotspotautomation.ui.PageList
import dev.pbaetz.hotspotautomation.ui.dateTimeFormatter
import dev.pbaetz.hotspotautomation.ui.phoneLocale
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
    RemindersScreen(
        reminders = reminders,
        onAdd = { adding = true },
        onEdit = { editedId = it },
        onDoneChange = viewModel::setDone,
        modifier = modifier
    )
    if (adding) {
        ReminderSheet(reminder = null, onSave = viewModel::add, onDelete = {}, onDismiss = { adding = false })
    }
    reminders?.find { it.reminder.id == editedId }?.let { (reminder) ->
        ReminderSheet(
            reminder = reminder,
            onSave = { name, period -> viewModel.edit(reminder.id, name, period) },
            onDelete = { viewModel.delete(reminder.id) },
            onDismiss = { editedId = null }
        )
    }
}

@Composable
private fun RemindersScreen(
    reminders: List<ListedReminder>?,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onDoneChange: (Long, Boolean) -> Unit,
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
            reminders.isEmpty() -> PageColumn(padding) { Text(stringResource(R.string.reminders_empty)) }
            else -> ReminderList(reminders, onEdit, onDoneChange, padding)
        }
    }
}

@Composable
private fun ReminderList(
    reminders: List<ListedReminder>,
    onEdit: (Long) -> Unit,
    onDoneChange: (Long, Boolean) -> Unit,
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
        items(reminders, key = { it.reminder.id }) { listed ->
            ReminderCard(
                listed = listed,
                dateFormat = dateFormat,
                onEdit = { onEdit(listed.reminder.id) },
                onDoneChange = { onDoneChange(listed.reminder.id, it) },
                modifier = Modifier.animateItem()
            )
        }
    }
}

/** Ticked while the Reminder is done for the current Period. A tap anywhere else opens it. */
@Composable
private fun ReminderCard(
    listed: ListedReminder,
    dateFormat: DateTimeFormatter,
    onEdit: () -> Unit,
    onDoneChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val reminder = listed.reminder
    val markAsDone = stringResource(R.string.reminder_mark_as_done, reminder.name)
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
                Text(reminder.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text =
                        reminder.lastDoneOn?.let { stringResource(R.string.reminder_last_done, dateFormat.format(it)) }
                            ?: stringResource(R.string.reminder_never_done),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(reminder.period.frequency),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

private val Period.frequency: Int
    get() = when (this) {
        Period.Week -> R.string.reminder_once_a_week
        Period.Month -> R.string.reminder_once_a_month
        Period.Year -> R.string.reminder_once_a_year
    }

@Preview
@Composable
private fun RemindersPreview() {
    HotspotAutomationTheme {
        RemindersScreen(
            reminders = listOf(
                ListedReminder(
                    Reminder(id = 1, "Charge to 100%", Period.Month, LocalDate.parse("2026-11-28")),
                    open = true
                ),
                ListedReminder(Reminder(id = 2, "Check the tyres", Period.Year), open = true),
                ListedReminder(
                    Reminder(id = 3, "Wash the car", Period.Week, LocalDate.parse("2026-12-27")),
                    open = false
                )
            ),
            onAdd = {},
            onEdit = {},
            onDoneChange = { _, _ -> }
        )
    }
}
