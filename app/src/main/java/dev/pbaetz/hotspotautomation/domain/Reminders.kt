package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.data.Moment
import dev.pbaetz.hotspotautomation.data.Reminder
import dev.pbaetz.hotspotautomation.data.ReminderDetails
import dev.pbaetz.hotspotautomation.data.ReminderRepository
import java.time.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toKotlinInstant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps the Reminders and notifies about them. Whether a Reminder is open is never stored, but follows
 * from the date it was last done and the current date. The rules about dates are in [ReminderCalendar].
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
    phoneCalendar: PhoneCalendar,
    private val deviceRepository: DeviceRepository,
    scope: CoroutineScope
) {
    private val calendar = ReminderCalendar(phoneCalendar)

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
     * otherwise in the order in which they were added. It uses the date from when it is collected or a
     * Reminder changes. So if midnight passes while the app is open, it is out of date until then.
     */
    val list: Flow<List<ListedReminder>> = repository.reminders.map(::listed)

    /** Whether any Reminder is [due][ListedReminder.due]. */
    val anyDue: Flow<Boolean> = list.map { reminders -> reminders.any(ListedReminder::due) }.distinctUntilChanged()

    /** Does nothing if the [details] are not [valid][ReminderDetails.isValid]. */
    suspend fun add(details: ReminderDetails) {
        if (!details.isValid) return
        mutex.withLock {
            val id = repository.add(details.trimmed(), firstPeriodOn = today())
            find(id)?.let { repository.update(it.skippingPassedTime(before = null)) }
            update()
        }
    }

    /**
     * Keeps the dates on which the Reminder was done. If the user changes how often it repeats, the first
     * Period begins anew. Does nothing if the [details] are not [valid][ReminderDetails.isValid].
     */
    suspend fun edit(id: Long, details: ReminderDetails) {
        if (!details.isValid) return
        change(id) {
            val samePeriods = details.period == it.details.period
            it.copy(details = details.trimmed(), firstPeriodOn = if (samePeriods) it.firstPeriodOn else today())
        }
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
        if (it.enabled && calendar.isInPeriodOf(it, today, date)) it.doneOn(today) else it
    }

    /** Restores the date before the last one. Does nothing once the Period in which it was done is over. */
    suspend fun undoMarkingAsDone(id: Long) = change(id) {
        if (calendar.isDone(it, today())) it.copy(lastDoneOn = it.previouslyDoneOn, previouslyDoneOn = null) else it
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
        val passed = calendar.isTimeToNotify(changed, now) && (before == null || !calendar.isTimeToNotify(before, now))
        return if (passed) changed.copy(timePassedOn = now.date) else changed
    }

    private suspend fun find(id: Long): Reminder? = repository.reminders.first().find { it.id == id }

    /** Notifies about the Reminders for [moment], which is happening now, and about those whose time has come. */
    private suspend fun update(moment: Moment? = null) {
        val now = now()
        val reminders = repository.reminders.first().map { reminder ->
            val toNotify = calendar.isTimeToNotify(reminder, now) ||
                (reminder.details.moment == moment && calendar.mayNotify(reminder, now.date))
            if (toNotify && notifier.show(reminder, now.date)) {
                reminder.copy(lastNotifiedOn = now.date).also { repository.update(it) }
            } else {
                reminder
            }
        }
        reminders.filterNot { calendar.canHaveNotification(it, now.date) }.forEach { notifier.dismiss(it.id) }
        val next = reminders.mapNotNull { calendar.nextUpdate(it, now) }.minOrNull()
        if (next == null) alarm.cancel() else alarm.setFor(next.toKotlinInstant())
    }

    private fun listed(reminders: List<Reminder>): List<ListedReminder> {
        val today = today()
        return reminders.map {
            val open = !calendar.isDone(it, today)
            ListedReminder(it, open = open, due = it.enabled && open && calendar.isInWindow(it, today))
        }.sortedWith(compareByDescending<ListedReminder> { it.reminder.enabled }.thenByDescending { it.enabledAndOpen })
    }

    /** Among those that are turned off, being open makes no difference to the order. */
    private val ListedReminder.enabledAndOpen: Boolean
        get() = reminder.enabled && open

    private fun today(): LocalDate = now().date

    private fun now(): LocalNow = calendar.at(clock.now())

    /** @property at the time since the phone started */
    private class Disconnection(val address: String, val at: Duration)

    private fun Reminder.doneOn(today: LocalDate): Reminder =
        if (calendar.isDone(this, today)) this else copy(lastDoneOn = today, previouslyDoneOn = lastDoneOn)

    private fun ReminderDetails.trimmed() = copy(name = name.trim())

    companion object {
        /** How long the Trigger Device has to stay disconnected until that counts as getting out. */
        val GETTING_OUT_DELAY = 30.seconds
    }
}
