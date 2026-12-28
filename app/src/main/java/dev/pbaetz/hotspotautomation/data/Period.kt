package dev.pbaetz.hotspotautomation.data

/** How often a Reminder has to be done: once in [count] calendar weeks, months or years in a row. */
data class Period(val count: Int, val unit: PeriodUnit) {
    /** Only a valid Period can be saved. */
    val isValid: Boolean
        get() = count in 1..MAX_COUNT

    companion object {
        /** Far more than anyone needs, but a limit keeps all dates and the Reminder Window in range. */
        const val MAX_COUNT = 99
    }
}
