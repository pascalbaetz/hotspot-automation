package dev.pbaetz.hotspotautomation.domain

import java.time.DayOfWeek
import java.time.ZoneId

/** A phone in Germany, until the test changes it. */
class FakePhoneCalendar : PhoneCalendar {
    var timeZone: ZoneId = ZoneId.of("Europe/Berlin")
    var firstDayOfWeek = DayOfWeek.MONDAY

    override fun timeZone(): ZoneId = timeZone

    override fun firstDayOfWeek(): DayOfWeek = firstDayOfWeek
}
