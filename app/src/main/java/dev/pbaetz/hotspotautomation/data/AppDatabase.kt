package dev.pbaetz.hotspotautomation.data

import androidx.room3.AutoMigration
import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
    entities = [TriggerDeviceEntity::class, SessionEntity::class, ReminderEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)]
)
@ColumnTypeConverters(DateTimeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun triggerDeviceDao(): TriggerDeviceDao

    abstract fun sessionDao(): SessionDao

    abstract fun reminderDao(): ReminderDao
}
