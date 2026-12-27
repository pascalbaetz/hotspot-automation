package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.data.Moment
import dev.pbaetz.hotspotautomation.data.Period
import dev.pbaetz.hotspotautomation.data.Reminder
import dev.pbaetz.hotspotautomation.data.ReminderDetails
import dev.pbaetz.hotspotautomation.data.ReminderRepository
import dev.pbaetz.hotspotautomation.data.timeOfDay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoField
import java.time.temporal.TemporalAdjusters
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Holds all rules about Reminders, their Periods and Reminder Windows. Whether a Reminder is open is
 * never stored, but follows from the date it was last done and the current date, which comes from
 * [clock] and [calendar].
 *
 * It notifies when [refresh] is called at the right time, and sets the [alarm] for the next one.
 *
 * It knows nothing about Sessions, so it works independently of [HotspotAutomation].
 */
class Reminders(
    private val repository: ReminderRepository,
    private val notifier: ReminderNotifier,
    private val alarm: ReminderAlarm,
    private val clock: PhoneClock,
    private val calendar: PhoneCalendar,
    private val deviceRepository: DeviceRepository,
    scope: CoroutineScope
) {
    /** Handles one change at a time, so that none overwrites another. */
    private val mutex = Mutex()

    /** Runs from the Trigger Device disconnecting until that counts as getting out. */
    private val gettingOut = LockedTimer(scope, mutex)

    /** Whether the phone has to stay awake, so that getting out is noticed on time. */
    val keepAwake: StateFlow<Boolean> = gettingOut.running

    /** Set while [gettingOut] runs. Not stored, so getting out goes unnoticed if the process dies meanwhile. */
    private var disconnection: Disconnection? = null

    /**
     * All Reminders: the open ones, then those that are done, then those that are turned off, and
     * otherwise in the order in which they were added. While it is collected, it follows the date, the
     * time zone and the first day of the week.
     */
    val list: Flow<List<ListedReminder>> =
        combine(repository.reminders, everyMinute()) { reminders, _ -> listed(reminders) }.distinctUntilChanged()

    /** Whether any Reminder is [due][ListedReminder.due]. */
    val anyDue: Flow<Boolean> = list.map { reminders -> reminders.any(ListedReminder::due) }.distinctUntilChanged()

    /** Does nothing if the [details] are not [valid][isValid]. */
    suspend fun add(details: ReminderDetails) {
        if (!isValid(details)) return
        mutex.withLock {
            val id = repository.add(details.trimmed())
            find(id)?.let { repository.update(it.skippingPassedTime(before = null)) }
            update()
        }
    }

    /** Keeps the dates on which the Reminder was done. Does nothing if the [details] are not [valid][isValid]. */
    suspend fun edit(id: Long, details: ReminderDetails) {
        if (isValid(details)) change(id) { it.copy(details = details.trimmed()) }
    }

    /** A Reminder that is turned off does not notify, but can still be marked as done. */
    suspend fun setEnabled(id: Long, enabled: Boolean) = change(id) { it.copy(enabled = enabled) }

    suspend fun delete(id: Long) = mutex.withLock {
        repository.delete(id)
        notifier.dismiss(id)
        update()
    }

    /** Marks the Reminder as done today. Does nothing if it is done for the current Period already. */
    suspend fun markAsDone(id: Long) = change(id) { it.doneOn(today()) }

    /**
     * Like [markAsDone], but does nothing if the notification, which was shown for [date], is from
     * another Period. The alarm that should have removed it may be late, and the Reminder may have
     * notified for the current Period since the tap.
     */
    suspend fun markAsDoneFromNotification(id: Long, date: LocalDate) = change(id) {
        val today = today()
        if (it.enabled && it.isInPeriodOf(today, date)) it.doneOn(today) else it
    }

    /** Restores the date before the last one. Does nothing once the Period in which it was done is over. */
    suspend fun undoMarkingAsDone(id: Long) = change(id) {
        if (it.isDoneOn(today())) it.copy(lastDoneOn = it.previouslyDoneOn, previouslyDoneOn = null) else it
    }

    /** Returns once the event has been handled. */
    suspend fun onDeviceConnected(address: String) {
        mutex.withLock {
            if (!isTriggerDevice(address)) return
            val previous = disconnection?.takeIf { it.address == address }
            gettingOut.cancel()
            disconnection = null
            if (previous != null && clock.sinceBoot() - previous.at >= GETTING_OUT_DELAY) {
                // The phone slept through the end of the delay, so the timer has not fired yet.
                update(Moment.GettingOut)
            }
            // Also after a short dropout. The limit of one notification a day keeps that from annoying.
            update(Moment.GettingIn)
        }
    }

    /** Returns once the event has been handled. Waiting until this counts as getting out goes on in the background. */
    suspend fun onDeviceDisconnected(address: String) {
        mutex.withLock {
            if (!isTriggerDevice(address) || disconnection?.address == address) return
            disconnection = Disconnection(address, clock.sinceBoot())
            gettingOut.start(GETTING_OUT_DELAY) {
                disconnection = null
                // The user may have chosen a different one in the meantime.
                if (isTriggerDevice(address)) update(Moment.GettingOut)
            }
        }
    }

    /**
     * Shows the notifications that are due, removes those that no longer apply, and sets the alarm. Has
     * to be called when the alarm goes off, when the phone has dropped it, and when the clock, the time
     * zone or the first day of the week has changed. Any further call does no harm.
     */
    suspend fun refresh() = mutex.withLock { update() }

    private suspend fun isTriggerDevice(address: String) = deviceRepository.triggerDevice.first()?.address == address

    private suspend fun change(id: Long, transform: (Reminder) -> Reminder) = mutex.withLock {
        val current = find(id)
        if (current != null) {
            val changed = transform(current)
            if (changed != current) repository.update(changed.skippingPassedTime(before = current))
        }
        update()
    }

    /**
     * Without this, a Reminder for the morning would notify the moment the user adds it in the evening.
     * If it was due [before] the change as well, the alarm is only late, and it still has to notify.
     */
    private fun Reminder.skippingPassedTime(before: Reminder?): Reminder {
        val now = now()
        val changed = copy(timePassedOn = null)
        val passed = changed.isToNotifyAt(now) && before?.isToNotifyAt(now) != true
        return if (passed) changed.copy(timePassedOn = now.date) else changed
    }

    private suspend fun find(id: Long): Reminder? = repository.reminders.first().find { it.id == id }

    /** Notifies about the Reminders for [moment], which is happening now, and about those whose time has come. */
    private suspend fun update(moment: Moment? = null) {
        val now = now()
        val reminders = repository.reminders.first().map { reminder ->
            val toNotify = reminder.isToNotifyAt(now) || reminder.isToNotifyAbout(moment, now.date)
            if (toNotify && notifier.show(reminder, now.date)) {
                reminder.copy(lastNotifiedOn = now.date).also { repository.update(it) }
            } else {
                reminder
            }
        }
        reminders.filterNot { it.canHaveNotificationOn(now.date) }.forEach { notifier.dismiss(it.id) }
        val next = reminders.filter(Reminder::enabled).minOfOrNull { it.nextUpdateAfter(now) }
        if (next == null) alarm.cancel() else alarm.setFor(next.toKotlinInstant())
    }

    /** When the Reminder notifies next, or earlier than that, when its notification goes away with its Period. */
    private fun Reminder.nextUpdateAfter(now: LocalNow): Instant {
        val nextNotification = generateSequence(now.date) { it.plusDays(1) }
            .filter { notifiesOn(it) }
            .map { timeOn(it, now.zone) }
            .first { it > now.instant }
        if (!canHaveNotificationOn(now.date)) return nextNotification
        val endOfPeriod = details.period.endOn(now.date).plusDays(1).atStartOfDay(now.zone).toInstant()
        return minOf(nextNotification, endOfPeriod)
    }

    /** Whether the time of today's notification has come. */
    private fun Reminder.isToNotifyAt(now: LocalNow): Boolean =
        enabled && notifiesOn(now.date) && timeOn(now.date, now.zone) <= now.instant

    private fun Reminder.isToNotifyAbout(moment: Moment?, date: LocalDate): Boolean =
        enabled && details.moment == moment && mayNotifyOn(date)

    /** Whether the Reminder notifies at a set time on [date], unless it does so earlier. */
    private fun Reminder.notifiesOn(date: LocalDate): Boolean =
        mayNotifyOn(date) && !timePassedOn.stillCountsOn(date) &&
            (details.moment is Moment.TimeOfDay || date == details.period.endOn(date))

    private fun Reminder.mayNotifyOn(date: LocalDate): Boolean =
        !isDoneOn(date) && isInWindow(date) && !lastNotifiedOn.stillCountsOn(date)

    /**
     * Whether what happened on this day still rules out a notification on [date]. That is also so if this
     * is the day after, because travelling west can take the phone back to the day before.
     */
    private fun LocalDate?.stillCountsOn(date: LocalDate): Boolean = this == date || this == date.plusDays(1)

    private fun Reminder.isInWindow(date: LocalDate): Boolean =
        date > details.period.endOn(date).minusDays(details.windowDays.toLong())

    /** A time that daylight saving time skips is moved by an hour, and the first one counts if there are two. */
    private fun Reminder.timeOn(date: LocalDate, zone: ZoneId): Instant =
        date.atTime(details.moment.timeOfDay ?: LAST_DAY_TIME).atZone(zone).toInstant()

    /** Whether a notification of this Reminder, should there be one, still applies on [date]. */
    private fun Reminder.canHaveNotificationOn(date: LocalDate): Boolean =
        enabled && !isDoneOn(date) && isInPeriodOf(date, lastNotifiedOn)

    private fun Reminder.doneOn(today: LocalDate): Reminder =
        if (isDoneOn(today)) this else copy(lastDoneOn = today, previouslyDoneOn = lastDoneOn)

    private fun listed(reminders: List<Reminder>): List<ListedReminder> {
        val today = today()
        return reminders.map {
            val open = !it.isDoneOn(today)
            ListedReminder(it, open = open, due = it.enabled && open && it.isInWindow(today))
        }.sortedWith(compareByDescending<ListedReminder> { it.reminder.enabled }.thenByDescending { it.enabledAndOpen })
    }

    /** Among those that are turned off, being open makes no difference to the order. */
    private val ListedReminder.enabledAndOpen: Boolean
        get() = reminder.enabled && open

    /** Whether the Reminder is done for the Period that contains [today]. */
    private fun Reminder.isDoneOn(today: LocalDate): Boolean = isInPeriodOf(today, lastDoneOn)

    /**
     * Whether [date] counts for the Period that contains [today]. The day after [today] always does,
     * because travelling west can take the phone back to the day before. Any other date in a later
     * Period is from a clock that was wrong, and does not count.
     */
    private fun Reminder.isInPeriodOf(today: LocalDate, date: LocalDate?): Boolean = date != null &&
        (date in details.period.startOn(today)..details.period.endOn(today) || date == today.plusDays(1))

    /** The first day of the Period that contains [date]. */
    private fun Period.startOn(date: LocalDate): LocalDate = when (this) {
        Period.Week -> date.with(TemporalAdjusters.previousOrSame(calendar.firstDayOfWeek()))
        Period.Month -> date.withDayOfMonth(1)
        Period.Year -> date.withDayOfYear(1)
    }

    /** The last day of the Period that contains [date]. */
    private fun Period.endOn(date: LocalDate): LocalDate = when (this) {
        Period.Week -> startOn(date).plusWeeks(1).minusDays(1)
        Period.Month -> date.with(TemporalAdjusters.lastDayOfMonth())
        Period.Year -> date.with(TemporalAdjusters.lastDayOfYear())
    }

    /**
     * Checking again is simpler than waiting for midnight, which the user can move by changing the
     * clock or the time zone, and which a timer misses while the phone sleeps.
     */
    private fun everyMinute(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(1.minutes)
        }
    }

    private fun today(): LocalDate = now().date

    private fun now() = LocalNow(clock.now().toJavaInstant(), calendar.timeZone())

    /** @property at the time since the phone started */
    private class Disconnection(val address: String, val at: Duration)

    /** One point in time for a whole change, so that midnight cannot fall in the middle of it. */
    private class LocalNow(val instant: Instant, val zone: ZoneId) {
        val date: LocalDate = instant.atZone(zone).toLocalDate()
    }

    companion object {
        private const val DEFAULT_DAYS_OF_WEEK = 2
        private const val DEFAULT_DAYS_OF_MONTH = 7
        private const val DEFAULT_DAYS_OF_YEAR = 30

        /** How long the Trigger Device has to stay disconnected until that counts as getting out. */
        val GETTING_OUT_DELAY = 30.seconds

        /** When a Reminder for getting in or out notifies on the last day of its Period, if it has not by then. */
        val LAST_DAY_TIME: LocalTime = LocalTime.of(18, 0)

        /** The time of day that is offered first. */
        val DEFAULT_TIME: LocalTime = LocalTime.of(18, 0)

        /** What a new Reminder begins with. Only the name is missing. */
        val NEW = ReminderDetails(
            name = "",
            period = Period.Month,
            windowDays = defaultWindowDays(Period.Month),
            moment = Moment.GettingOut
        )

        /** Only valid details can be saved. */
        fun isValid(details: ReminderDetails): Boolean =
            isValidName(details.name) && isValidWindow(details.period, details.windowDays)

        fun isValidName(name: CharSequence): Boolean = name.isNotBlank()

        fun isValidWindow(period: Period, days: Int): Boolean = days in 1..maxWindowDays(period)

        /** The length of the Reminder Window until the user changes it. */
        fun defaultWindowDays(period: Period): Int = when (period) {
            Period.Week -> DEFAULT_DAYS_OF_WEEK
            Period.Month -> DEFAULT_DAYS_OF_MONTH
            Period.Year -> DEFAULT_DAYS_OF_YEAR
        }

        /** The length of the longest such Period. In a shorter one, it stands for all of it. */
        fun maxWindowDays(period: Period): Int = when (period) {
            Period.Week -> ChronoField.DAY_OF_WEEK
            Period.Month -> ChronoField.DAY_OF_MONTH
            Period.Year -> ChronoField.DAY_OF_YEAR
        }.range().maximum.toInt()

        private fun ReminderDetails.trimmed() = copy(name = name.trim())
    }
}
