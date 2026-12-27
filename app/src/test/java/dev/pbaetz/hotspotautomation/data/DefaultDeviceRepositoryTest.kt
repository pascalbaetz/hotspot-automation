package dev.pbaetz.hotspotautomation.data

import android.database.SQLException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import dev.pbaetz.hotspotautomation.bluetooth.PairedDevicesSource
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Runs against a real Room database and a real DataStore file. */
@RunWith(RobolectricTestRunner::class)
class DefaultDeviceRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private var process: Process? = null

    /** Of the running process. */
    private val history: SessionHistoryRepository
        get() = DefaultSessionHistoryRepository(checkNotNull(process).database)

    @After
    fun tearDown() = runBlocking { stopProcess() }

    @Test
    fun `there is no Trigger Device before one is chosen`() = runTest {
        val repository = startProcess()

        assertNull(repository.triggerDevice.first())
    }

    @Test
    fun `the chosen device is the Trigger Device`() = runTest {
        val repository = startProcess()

        repository.setTriggerDevice(CAR)

        assertEquals(CAR, repository.triggerDevice.first())
    }

    @Test
    fun `choosing a different device makes only that one active and keeps the earlier one`() = runTest {
        val repository = startProcess()
        repository.setTriggerDevice(CAR)

        repository.setTriggerDevice(HEADPHONES)

        assertEquals(HEADPHONES, repository.triggerDevice.first())
        assertEquals(listOf("Car", "Headphones (active)"), rememberedDevices())
    }

    @Test
    fun `if choosing a different device fails halfway, the earlier one stays the Trigger Device`() = runTest {
        val repository = startProcess()
        repository.setTriggerDevice(CAR)
        rejectNewRows()

        assertThrows(SQLException::class.java) { runBlocking { repository.setTriggerDevice(HEADPHONES) } }

        assertEquals(CAR, repository.triggerDevice.first())
    }

    @Test
    fun `choosing an earlier device again reuses its row and updates its name`() = runTest {
        val repository = startProcess()
        repository.setTriggerDevice(CAR)
        repository.setTriggerDevice(HEADPHONES)

        repository.setTriggerDevice(CAR.copy(name = "New car"))

        assertEquals(CAR.copy(name = "New car"), repository.triggerDevice.first())
        assertEquals(listOf("New car (active)", "Headphones"), rememberedDevices())
    }

    @Test
    fun `the Trigger Device survives a restart`() = runTest {
        startProcess().setTriggerDevice(CAR)

        val repository = startProcess()

        assertEquals(CAR, repository.triggerDevice.first())
    }

    @Test
    fun `after the update from 0_1_0, no Trigger Device is chosen, no Session runs and the settings are kept`() =
        runTest {
            saveSettingsOfVersion010()

            val repository = startProcess()

            assertNull(repository.triggerDevice.first())
            assertFalse(repository.notificationsEnabled.first())
            assertEquals(FailedToggle(Toggle.TurnOff, SwitchFailure.TileNotFound), repository.lastFailedToggle.first())
            // The update ends a running Session, because its Trigger Device is no longer the chosen one.
            assertNull(repository.session.first())
        }

    @Test
    fun `after the update from 0_1_0, the device can be chosen once more`() = runTest {
        saveSettingsOfVersion010()
        val repository = startProcess()

        repository.setTriggerDevice(CAR)

        assertEquals(CAR, repository.triggerDevice.first())
    }

    @Test
    fun `a running Session survives a restart with its start and its outcome so far`() = runTest {
        val outcomes = listOf(
            SessionOutcome.TurnedOn,
            SessionOutcome.AlreadyOn,
            SessionOutcome.TurningOnFailed(SwitchFailure.TileNotFound)
        )
        val sessions = outcomes.map { session(MORNING, outcome = it) }

        val restored = sessions.map {
            startProcess().saveSession(it)
            startProcess().session.first()
        }

        assertEquals(sessions, restored)
    }

    @Test
    fun `a Session leaves nothing behind for the next one`() = runTest {
        val repository = startProcess()
        val next = session(MORNING, outcome = SessionOutcome.TurningOffFailed(SwitchFailure.NoResponse))
        repository.saveSession(
            next.copy(
                disconnectedAt = 90.seconds,
                outcome = SessionOutcome.TurningOffFailed(SwitchFailure.TileNotFound)
            )
        )

        repository.saveSession(next)

        assertEquals(next, repository.session.first())
    }

    @Test
    fun `after a Session is removed, none runs`() = runTest {
        val repository = startProcess()
        repository.saveSession(session(MORNING))

        repository.saveSession(null)

        assertNull(repository.session.first())
    }

    @Test
    fun `without a recorded Session, the history is empty`() = runTest {
        startProcess()

        assertEquals(emptyList<EndedSession>(), history.sessions.first())
        assertNull(history.lastSession.first())
    }

    @Test
    fun `recorded Sessions survive a restart, the newest first`() = runTest {
        startProcess().setTriggerDevice(CAR)
        val outcomes = listOf(
            SessionOutcome.TurnedOn,
            SessionOutcome.AlreadyOn,
            SessionOutcome.TurningOnFailed(SwitchFailure.TileNotFound),
            SessionOutcome.TurningOffFailed(SwitchFailure.NoResponse)
        )
        val sessions = outcomes.mapIndexed { hour, outcome ->
            val session = session(MORNING + hour.hours, outcome = outcome)
            val endedAt = session.startedAt + 20.minutes
            history.record(session, endedAt)
            EndedSession(session.id, session.startedAt, endedAt, CAR, outcome)
        }

        startProcess()

        assertEquals(sessions.reversed(), history.sessions.first())
        assertEquals(sessions.last(), history.lastSession.first())
    }

    @Test
    fun `recording the same Session twice keeps the first entry`() = runTest {
        startProcess().setTriggerDevice(CAR)
        val session = session(MORNING)
        history.record(session, MORNING + 20.minutes)

        history.record(session, MORNING + 3.hours)

        assertEquals(
            listOf(EndedSession(session.id, MORNING, MORNING + 20.minutes, CAR, SessionOutcome.TurnedOn)),
            history.sessions.first()
        )
    }

    @Test
    fun `two Sessions with the same start time both stay in the history`() = runTest {
        startProcess().setTriggerDevice(CAR)
        val sessions = listOf(session(MORNING), session(MORNING))

        sessions.forEach { history.record(it, MORNING + 20.minutes) }

        assertEquals(sessions.map { it.id }.toSet(), history.sessions.first().map(EndedSession::id).toSet())
    }

    @Test
    fun `changing the outcome of a Session leaves the others as they are`() = runTest {
        startProcess().setTriggerDevice(CAR)
        val session = session(MORNING)
        history.record(session, MORNING + 20.minutes)
        history.record(session(MORNING + 1.hours), MORNING + 2.hours)
        val failed = SessionOutcome.TurningOffFailed(SwitchFailure.AccessibilityServiceNotRunning)

        history.changeOutcome(session.id, failed)

        assertEquals(listOf(SessionOutcome.TurnedOn, failed), history.sessions.first().map(EndedSession::outcome))
    }

    @Test
    fun `past Sessions keep their Trigger Device after a different one is chosen`() = runTest {
        val repository = startProcess()
        repository.setTriggerDevice(CAR)
        history.record(session(MORNING), MORNING + 20.minutes)

        repository.setTriggerDevice(HEADPHONES)
        history.record(session(MORNING + 1.hours, HEADPHONES), MORNING + 2.hours)

        assertEquals(listOf(HEADPHONES, CAR), history.sessions.first().map(EndedSession::triggerDevice))
    }

    @Test
    fun `choosing an earlier device again keeps its past Sessions`() = runTest {
        val repository = startProcess()
        repository.setTriggerDevice(CAR)
        history.record(session(MORNING), MORNING + 20.minutes)
        repository.setTriggerDevice(HEADPHONES)

        repository.setTriggerDevice(CAR)

        assertEquals(listOf(CAR), history.sessions.first().map(EndedSession::triggerDevice))
    }

    @Test
    fun `clearing the history removes all Sessions and keeps the Trigger Devices`() = runTest {
        val repository = startProcess()
        repository.setTriggerDevice(CAR)
        history.record(session(MORNING), MORNING + 20.minutes)
        repository.setTriggerDevice(HEADPHONES)
        history.record(session(MORNING + 1.hours, HEADPHONES), MORNING + 2.hours)

        history.clear()

        assertEquals(emptyList<EndedSession>(), history.sessions.first())
        assertNull(history.lastSession.first())
        assertEquals(HEADPHONES, repository.triggerDevice.first())
        assertEquals(listOf("Car", "Headphones (active)"), rememberedDevices())
    }

    private fun session(startedAt: Instant, device: Device = CAR, outcome: SessionOutcome = SessionOutcome.TurnedOn) =
        SessionRecord(
            UUID.randomUUID(),
            bootCount = 7,
            device.address,
            HotspotOwnership.NotOwned,
            disconnectedAt = null,
            startedAt,
            outcome
        )

    /**
     * Leaves the DataStore file as version 0.1.0 does, which kept the Trigger Device in it as well. The
     * keys are spelled out, so that renaming one in the repository fails here.
     */
    private suspend fun saveSettingsOfVersion010() {
        startProcess()
        checkNotNull(process).dataStore.edit { preferences ->
            preferences[stringPreferencesKey("trigger_device_address")] = CAR.address
            preferences[stringPreferencesKey("trigger_device_name")] = CAR.name
            preferences[booleanPreferencesKey("notifications_enabled")] = false
            preferences[intPreferencesKey("session_boot_count")] = 7
            preferences[stringPreferencesKey("session_trigger_device_address")] = CAR.address
            preferences[stringPreferencesKey("session_ownership")] = "Owned"
            preferences[longPreferencesKey("session_disconnected_at_millis")] = 90_000
            preferences[stringPreferencesKey("last_failed_toggle")] = "TurnOff"
            preferences[stringPreferencesKey("last_failed_toggle_reason")] = "TileNotFound"
        }
        stopProcess()
        // 0.1.0 has no database yet.
        folder.root.listFiles { file -> file.name.startsWith(DATABASE) }?.forEach(File::delete)
    }

    /** Stands in for anything that interrupts the change, such as a full disk or the process dying. */
    private suspend fun rejectNewRows() = checkNotNull(process).database.useWriterConnection {
        it.executeSQL(
            "CREATE TRIGGER reject BEFORE INSERT ON trigger_devices BEGIN SELECT RAISE(ABORT, 'rejected'); END"
        )
    }

    /**
     * Every device chosen so far, in the order in which their rows were added. The repository only
     * reveals the active one, so this reads the table that the Session History will refer to.
     */
    private suspend fun rememberedDevices(): List<String> = checkNotNull(process).database.useReaderConnection {
        it.usePrepared("SELECT name, active FROM trigger_devices ORDER BY rowid") { row ->
            buildList {
                while (row.step()) add(if (row.getBoolean(1)) "${row.getText(0)} (active)" else row.getText(0))
            }
        }
    }

    /** Opens the files as a new app process does, after the previous one is gone. */
    private suspend fun startProcess(): DeviceRepository {
        stopProcess()
        val database = Room.databaseBuilder<AppDatabase>(context, File(folder.root, DATABASE).path).build()
        val scope = CoroutineScope(Job())
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) {
            File(folder.root, "settings.preferences_pb")
        }
        process = Process(database, dataStore, scope)
        return DefaultDeviceRepository(PairedDevicesSource(context), dataStore, database)
    }

    private suspend fun stopProcess() {
        process?.let {
            it.database.close()
            it.scope.coroutineContext.job.cancelAndJoin()
        }
        process = null
    }

    private class Process(val database: AppDatabase, val dataStore: DataStore<Preferences>, val scope: CoroutineScope)

    private companion object {
        const val DATABASE = "app.db"
        val MORNING = Instant.parse("2026-12-27T08:00:00Z")
        val CAR = Device(address = "00:11:22:33:44:55", name = "Car")
        val HEADPHONES = Device(address = "66:77:88:99:AA:BB", name = "Headphones")
    }
}
