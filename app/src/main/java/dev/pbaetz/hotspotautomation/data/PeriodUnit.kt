package dev.pbaetz.hotspotautomation.data

import java.time.temporal.ChronoUnit

/** What a [Period] is counted in. Stored by name, so the names must stay the same. */
enum class PeriodUnit(val chronoUnit: ChronoUnit) {
    Week(ChronoUnit.WEEKS),
    Month(ChronoUnit.MONTHS),
    Year(ChronoUnit.YEARS)
}
