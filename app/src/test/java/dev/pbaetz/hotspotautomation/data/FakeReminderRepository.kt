package dev.pbaetz.hotspotautomation.data

import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.yield

class FakeReminderRepository : ReminderRepository {
    override val reminders = MutableStateFlow<List<Reminder>>(emptyList())
    private var lastId = 0L

    override suspend fun add(details: ReminderDetails, firstPeriodOn: LocalDate): Long {
        // Like Room, it suspends, so that other events can come in between.
        yield()
        reminders.value += Reminder(++lastId, details, firstPeriodOn)
        return lastId
    }

    override suspend fun update(reminder: Reminder) {
        yield()
        reminders.value = reminders.value.map { if (it.id == reminder.id) reminder else it }
    }

    override suspend fun delete(id: Long) {
        yield()
        reminders.value = reminders.value.filter { it.id != id }
    }
}
