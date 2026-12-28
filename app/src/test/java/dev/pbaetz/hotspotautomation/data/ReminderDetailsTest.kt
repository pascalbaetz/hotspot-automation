package dev.pbaetz.hotspotautomation.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderDetailsTest {
    private val valid = ReminderDetails.NEW.copy(name = "Charge")

    @Test
    fun `a new Reminder begins as monthly and with getting out`() {
        assertEquals(Period(1, PeriodUnit.Month), ReminderDetails.NEW.period)
        assertEquals(Moment.GettingOut, ReminderDetails.NEW.moment)
    }

    @Test
    fun `details need a name`() {
        assertTrue(valid.isValid)
        assertFalse(valid.copy(name = " ").isValid)
    }

    @Test
    fun `the Reminder Window begins as 2 days of a week, 7 of a month and 30 of a year`() {
        assertEquals(listOf(2, 7, 30), PeriodUnit.entries.map(PeriodUnit::defaultWindowDays))
        assertEquals(ReminderDetails.NEW.period.unit.defaultWindowDays, ReminderDetails.NEW.windowDays)
    }

    @Test
    fun `a Reminder Window has at least one day and at most the whole Period`() {
        assertEquals(listOf(7, 31, 366), PeriodUnit.entries.map { Period(1, it).maxWindowDays })
        val week = valid.copy(period = Period(1, PeriodUnit.Week))
        assertEquals(listOf(1, 7), listOf(0, 1, 7, 8).filter { week.copy(windowDays = it).isValid })
    }

    @Test
    fun `the longest Reminder Window grows with the number of weeks, months or years`() {
        // July and August, or December and January
        assertEquals(62, Period(2, PeriodUnit.Month).maxWindowDays)
        // With one 30-day month among them
        assertEquals(92, Period(3, PeriodUnit.Month).maxWindowDays)
        assertEquals(21, Period(3, PeriodUnit.Week).maxWindowDays)
        // With one leap day
        assertEquals(731, Period(2, PeriodUnit.Year).maxWindowDays)
        // With two
        assertEquals(1827, Period(5, PeriodUnit.Year).maxWindowDays)
    }

    @Test
    fun `a Period has at least one week, month or year and at most 99`() {
        assertEquals(
            listOf(1, 99),
            listOf(0, 1, 99, 100).filter { valid.copy(period = Period(it, PeriodUnit.Month)).isValid }
        )
    }
}
