package dev.pbaetz.hotspotautomation.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room3.Room
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Opens a database that an earlier version of the app has left behind. */
@RunWith(RobolectricTestRunner::class)
class AppDatabaseMigrationTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun `Reminders from version 1 repeat every week, month or year and keep their state`() = runTest {
        createDatabase(version = 1) {
            execSQL(
                "INSERT INTO reminders VALUES (3, 'Charge', 'Month', 7, 'TimeOfDay', '08:05', 1, " +
                    "'2026-12-20', '2026-11-28', '2026-12-19', '2026-12-18')"
            )
            execSQL("INSERT INTO reminders VALUES (5, 'Wash', 'Week', 2, 'GettingIn', NULL, 0, NULL, NULL, NULL, NULL)")
            execSQL(
                "INSERT INTO reminders VALUES (6, 'Tyres', 'Year', 366, 'GettingOut', NULL, 1, NULL, NULL, NULL, NULL)"
            )
        }

        val database = Room.databaseBuilder<AppDatabase>(context, NAME).build()
        val reminders = DefaultReminderRepository(database).reminders.first()
        database.close()

        val charge = ReminderDetails("Charge", Period(1, PeriodUnit.Month), 7, Moment.TimeOfDay(LocalTime.of(8, 5)))
        val wash = ReminderDetails("Wash", Period(1, PeriodUnit.Week), 2, Moment.GettingIn)
        val tyres = ReminderDetails("Tyres", Period(1, PeriodUnit.Year), 366, Moment.GettingOut)
        assertEquals(
            listOf(
                Reminder(
                    id = 3,
                    details = charge,
                    firstPeriodOn = ANY_DATE,
                    lastDoneOn = LocalDate.of(2026, 12, 20),
                    previouslyDoneOn = LocalDate.of(2026, 11, 28),
                    lastNotifiedOn = LocalDate.of(2026, 12, 19),
                    timePassedOn = LocalDate.of(2026, 12, 18)
                ),
                Reminder(id = 5, details = wash, firstPeriodOn = ANY_DATE, enabled = false),
                Reminder(id = 6, details = tyres, firstPeriodOn = ANY_DATE)
            ),
            reminders.map { it.copy(firstPeriodOn = ANY_DATE) }
        )
    }

    /** Creates the tables as the exported schema of that [version] describes them. */
    private fun createDatabase(version: Int, fill: SQLiteDatabase.() -> Unit) {
        val schema = JSONObject(File("schemas/${AppDatabase::class.qualifiedName}/$version.json").readText())
            .getJSONObject("database")
        val file = context.getDatabasePath(NAME)
        checkNotNull(file.parentFile).mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { database ->
            schema.getJSONArray("entities").objects().forEach { entity ->
                val statements = listOf(entity) + entity.optJSONArray("indices")?.objects().orEmpty()
                statements.forEach {
                    database.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            repeat(setup.length()) { database.execSQL(setup.getString(it)) }
            database.version = version
            database.fill()
        }
    }

    private fun JSONArray.objects(): List<JSONObject> = List(length(), ::getJSONObject)

    private companion object {
        const val NAME = "app.db"

        /** With a Period of a single week, month or year, the date makes no difference. */
        val ANY_DATE: LocalDate = LocalDate.EPOCH
    }
}
