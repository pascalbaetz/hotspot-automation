package dev.pbaetz.hotspotautomation.domain

import kotlin.time.Instant

/** Remembers when it is set for. The test makes it go off. */
class FakeReminderAlarm : ReminderAlarm {
    /** Null while no alarm is set. */
    var time: Instant? = null
        private set

    override fun setFor(time: Instant) {
        this.time = time
    }

    override fun cancel() {
        time = null
    }
}
