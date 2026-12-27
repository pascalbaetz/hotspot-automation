package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.FakeDeviceRepository
import dev.pbaetz.hotspotautomation.data.FakeReminderRepository
import dev.pbaetz.hotspotautomation.data.Moment
import dev.pbaetz.hotspotautomation.data.Period
import dev.pbaetz.hotspotautomation.data.ReminderDetails
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope

/**
 * What the tests of [Reminders] share: fakes, virtual time, and steps such as a drive. Every date and
 * time in them is what the phone's clock shows.
 */
open class RemindersFixture {
    private val repository = FakeReminderRepository()
    protected val deviceRepository = FakeDeviceRepository().apply { triggerDevice.value = CAR }
    protected val calendar = FakePhoneCalendar()
    protected var clock: FakePhoneClock? = null
    private lateinit var scope: CoroutineScope
    protected val alarm = FakeReminderAlarm()
    protected val notifier = FakeReminderNotifier(::localTime)

    /** On a phone whose clock shows [at]. */
    protected fun TestScope.reminders(at: String): Reminders {
        clock = FakePhoneClock(testScheduler)
        scope = backgroundScope
        passTimeUntil(at)
        return restartProcess()
    }

    /** A new process, which only knows what is stored. */
    protected fun restartProcess() =
        Reminders(repository, notifier, alarm, checkNotNull(clock), calendar, deviceRepository, scope)

    private fun localTime(): String =
        checkNotNull(clock).now().toJavaInstant().atZone(calendar.timeZone).toLocalDateTime().toString()

    /** When the phone's clock shows [localTime]. */
    private fun instantOf(localTime: String): Instant =
        LocalDateTime.parse(localTime).atZone(calendar.timeZone).toInstant().toKotlinInstant()

    /** Lets the phone sleep until its clock shows [localTime]. */
    protected fun passTimeUntil(localTime: String) {
        val clock = checkNotNull(clock)
        clock.sleep(instantOf(localTime) - clock.now())
    }

    /** Like [passTimeUntil], but with the alarm going off whenever it is set for. */
    protected suspend fun Reminders.runUntil(localTime: String) {
        val clock = checkNotNull(clock)
        val target = instantOf(localTime)
        while (true) {
            val next = alarm.time?.takeIf { it <= target } ?: break
            if (next > clock.now()) clock.sleep(next - clock.now())
            // Android forgets an alarm once it has gone off.
            alarm.cancel()
            refresh()
        }
        clock.sleep(target - clock.now())
    }

    /** Has the Trigger Device connected in between, and waits until it counts as disconnected. */
    protected suspend fun Reminders.drive(from: String, to: String) {
        passTimeUntil(from)
        onDeviceConnected(CAR.address)
        passTimeUntil(to)
        onDeviceDisconnected(CAR.address)
        delay(31.seconds)
    }

    protected fun timeOfDay(text: String): Moment = Moment.TimeOfDay(LocalTime.parse(text))

    protected suspend fun Reminders.add(
        name: String,
        period: Period,
        windowDays: Int = 7,
        moment: Moment = timeOfDay("18:00")
    ) = add(ReminderDetails(name, period, windowDays, moment))

    protected suspend fun Reminders.edit(
        id: Long,
        name: String,
        period: Period,
        windowDays: Int = 7,
        moment: Moment = timeOfDay("18:00")
    ) = edit(id, ReminderDetails(name, period, windowDays, moment))

    protected suspend fun Reminders.addDone(
        name: String,
        period: Period,
        windowDays: Int = 7,
        moment: Moment = timeOfDay("18:00")
    ) {
        add(name, period, windowDays, moment)
        markAsDone(idOf(name))
    }

    protected suspend fun Reminders.tapDone(notification: FakeReminderNotifier.Notification) =
        markAsDoneFromNotification(notification.reminderId, notification.date)

    protected fun idOf(name: String): Long = repository.reminders.value.first { it.details.name == name }.id

    /** The list as the user sees it now. */
    protected suspend fun Reminders.shown(): List<String> = list.first().map(::describe)

    /** Everything the user sees from now on while the list stays open. */
    protected fun Reminders.keepShowing(scope: CoroutineScope): List<List<String>> {
        val shown = mutableListOf<List<String>>()
        scope.launch { list.collect { shown += it.map(::describe) } }
        return shown
    }

    private fun describe(listed: ListedReminder): String {
        val lastDoneOn: LocalDate? = listed.reminder.lastDoneOn
        val state = if (listed.open) "open" else "done"
        return "${listed.reminder.details.name}: $state, ${lastDoneOn?.let { "last done $it" } ?: "never done"}"
    }

    protected companion object {
        const val CHARGE = "Charge"
        const val TYRES = "Tyres"
        val CAR = Device("00:00:00:00:00:01", "Car")
        val HEADPHONES = Device("00:00:00:00:00:02", "Headphones")
        val BERLIN: ZoneId = ZoneId.of("Europe/Berlin")
        val NEW_YORK: ZoneId = ZoneId.of("America/New_York")
    }
}
