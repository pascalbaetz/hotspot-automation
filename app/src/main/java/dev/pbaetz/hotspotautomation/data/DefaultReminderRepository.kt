package dev.pbaetz.hotspotautomation.data

import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class DefaultReminderRepository @Inject constructor(database: AppDatabase) : ReminderRepository {
    private val dao = database.reminderDao()

    override val reminders: Flow<List<Reminder>> = dao.all().map { rows -> rows.map(ReminderEntity::toReminder) }

    override suspend fun add(details: ReminderDetails, firstPeriodOn: LocalDate): Long =
        dao.insert(Reminder(NEW_ID, details, firstPeriodOn).toEntity())

    override suspend fun update(reminder: Reminder) = dao.update(reminder.toEntity())

    override suspend fun delete(id: Long) = dao.delete(id)

    private companion object {
        /** Makes Room assign an id. */
        const val NEW_ID = 0L
    }
}

private fun ReminderEntity.toReminder() = Reminder(
    id = id,
    details = ReminderDetails(name, Period(periodCount, periodUnit), windowDays, moment.at(time)),
    firstPeriodOn = firstPeriodOn,
    enabled = enabled,
    lastDoneOn = lastDoneOn,
    previouslyDoneOn = previouslyDoneOn,
    lastNotifiedOn = lastNotifiedOn,
    timePassedOn = timePassedOn
)

private fun Reminder.toEntity() = ReminderEntity(
    id = id,
    name = details.name,
    periodUnit = details.period.unit,
    periodCount = details.period.count,
    firstPeriodOn = firstPeriodOn,
    windowDays = details.windowDays,
    moment = details.moment.kind,
    time = details.moment.timeOfDay,
    enabled = enabled,
    lastDoneOn = lastDoneOn,
    previouslyDoneOn = previouslyDoneOn,
    lastNotifiedOn = lastNotifiedOn,
    timePassedOn = timePassedOn
)
