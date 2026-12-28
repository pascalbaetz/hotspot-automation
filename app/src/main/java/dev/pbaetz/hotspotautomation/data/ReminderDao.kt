package dev.pbaetz.hotspotautomation.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    /** In the order in which they were added, because ids only grow. */
    @Query("SELECT * FROM reminders ORDER BY id")
    fun all(): Flow<List<ReminderEntity>>

    /** Returns the id. */
    @Insert
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)
}
