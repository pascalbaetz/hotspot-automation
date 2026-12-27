package dev.pbaetz.hotspotautomation.data

import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class DefaultReminderRepository @Inject constructor(database: AppDatabase) : ReminderRepository {
    private val dao = database.reminderDao()

    override val reminders: Flow<List<Reminder>> = dao.all().map { rows -> rows.map(ReminderEntity::toReminder) }

    override suspend fun add(details: ReminderDetails): Long = dao.insert(Reminder(NEW_ID, details).toEntity())

    override suspend fun update(reminder: Reminder) = dao.update(reminder.toEntity())

    override suspend fun delete(id: Long) = dao.delete(id)

    private companion object {
        /** Makes Room assign an id. */
        const val NEW_ID = 0L
    }
}

private fun ReminderEntity.toReminder() = Reminder(
    id = id,
    details = ReminderDetails(name, period, windowDays, moment(moment, time)),
    enabled = enabled,
    lastDoneOn = lastDoneOn?.let(LocalDate::parse),
    previouslyDoneOn = previouslyDoneOn?.let(LocalDate::parse),
    lastNotifiedOn = lastNotifiedOn?.let(LocalDate::parse),
    timePassedOn = timePassedOn?.let(LocalDate::parse)
)

private fun moment(kind: MomentKind, time: String?): Moment = when (kind) {
    MomentKind.GettingIn -> Moment.GettingIn
    MomentKind.GettingOut -> Moment.GettingOut
    MomentKind.TimeOfDay -> Moment.TimeOfDay(LocalTime.parse(checkNotNull(time)))
}

private fun Reminder.toEntity() = ReminderEntity(
    id = id,
    name = details.name,
    period = details.period,
    windowDays = details.windowDays,
    moment = details.moment.kind,
    time = details.moment.timeOfDay?.toString(),
    enabled = enabled,
    lastDoneOn = lastDoneOn?.toString(),
    previouslyDoneOn = previouslyDoneOn?.toString(),
    lastNotifiedOn = lastNotifiedOn?.toString(),
    timePassedOn = timePassedOn?.toString()
)
