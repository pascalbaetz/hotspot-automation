package dev.pbaetz.hotspotautomation.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    /** The newest first, at most [limit]. A negative [limit] means all. */
    @Query(
        """
        SELECT sessions.*, trigger_devices.name AS triggerDeviceName
        FROM sessions JOIN trigger_devices ON trigger_devices.address = sessions.triggerDeviceAddress
        ORDER BY startedAtMillis DESC LIMIT :limit
        """
    )
    fun newest(limit: Int): Flow<List<SessionWithDeviceName>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnlessPresent(session: SessionEntity)

    @Query("UPDATE sessions SET outcome = :outcome, failureReason = :failureReason WHERE startedAtMillis = :startedAt")
    suspend fun updateOutcome(startedAt: Long, outcome: StoredOutcome, failureReason: SwitchFailure?)

    @Query("DELETE FROM sessions")
    suspend fun deleteAll()
}
