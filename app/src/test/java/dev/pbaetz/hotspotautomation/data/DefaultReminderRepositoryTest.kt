package dev.pbaetz.hotspotautomation.data

import androidx.room3.Room
import androidx.room3.useReaderConnection
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Runs against a real Room database. */
@RunWith(RobolectricTestRunner::class)
class DefaultReminderRepositoryTest {
    private val database = Room.inMemoryDatabaseBuilder<AppDatabase>(RuntimeEnvironment.getApplication()).build()
    private val repository = DefaultReminderRepository(database)

    @After
    fun tearDown() = database.close()

    @Test
    fun `a new Reminder without a time and dates comes back as it was added`() = runTest {
        val id = repository.add(WASH, ADDED_ON)

        assertEquals(listOf(Reminder(id, WASH, ADDED_ON)), repository.reminders.first())
    }

    @Test
    fun `the time and every date come back as they were stored`() = runTest {
        val changed = changedReminder(id = repository.add(WASH, ADDED_ON))

        repository.update(changed)

        assertEquals(listOf(changed), repository.reminders.first())
    }

    @Test
    fun `the time and the dates are stored as ISO 8601 text`() = runTest {
        repository.update(changedReminder(id = repository.add(WASH, ADDED_ON)))

        assertEquals(
            listOf("08:05", "2026-12-24", "2026-12-27", "2025-01-02", "2026-12-26", "2026-12-25"),
            storedTexts()
        )
    }

    private fun changedReminder(id: Long) = Reminder(
        id = id,
        details = WASH.copy(moment = Moment.TimeOfDay(LocalTime.of(8, 5))),
        firstPeriodOn = LocalDate.of(2026, 12, 24),
        enabled = false,
        lastDoneOn = LocalDate.of(2026, 12, 27),
        previouslyDoneOn = LocalDate.of(2025, 1, 2),
        lastNotifiedOn = LocalDate.of(2026, 12, 26),
        timePassedOn = LocalDate.of(2026, 12, 25)
    )

    private suspend fun storedTexts(): List<String> = database.useReaderConnection {
        it.usePrepared(
            "SELECT time, firstPeriodOn, lastDoneOn, previouslyDoneOn, lastNotifiedOn, timePassedOn FROM reminders"
        ) { row ->
            row.step()
            List(row.getColumnCount(), row::getText)
        }
    }

    private companion object {
        val ADDED_ON: LocalDate = LocalDate.of(2026, 12, 23)
        val WASH =
            ReminderDetails("Wash the car", Period(2, PeriodUnit.Month), windowDays = 7, moment = Moment.GettingOut)
    }
}
