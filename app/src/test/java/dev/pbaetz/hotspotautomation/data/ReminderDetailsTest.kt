package dev.pbaetz.hotspotautomation.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderDetailsTest {
    private val valid = ReminderDetails.NEW.copy(name = "Charge")

    @Test
    fun `a new Reminder begins as monthly and with getting out`() {
        assertEquals(Period.Month, ReminderDetails.NEW.period)
        assertEquals(Moment.GettingOut, ReminderDetails.NEW.moment)
    }

    @Test
    fun `details need a name`() {
        assertTrue(valid.isValid)
        assertFalse(valid.copy(name = " ").isValid)
    }

    @Test
    fun `the Reminder Window begins as 2 days of a week, 7 of a month and 30 of a year`() {
        assertEquals(listOf(2, 7, 30), Period.entries.map(Period::defaultWindowDays))
        assertEquals(ReminderDetails.NEW.period.defaultWindowDays, ReminderDetails.NEW.windowDays)
    }

    @Test
    fun `a Reminder Window has at least one day and at most the whole Period`() {
        assertEquals(listOf(7, 31, 366), Period.entries.map(Period::maxWindowDays))
        val week = valid.copy(period = Period.Week)
        assertEquals(listOf(1, 7), listOf(0, 1, 7, 8).filter { week.copy(windowDays = it).isValid })
    }
}
