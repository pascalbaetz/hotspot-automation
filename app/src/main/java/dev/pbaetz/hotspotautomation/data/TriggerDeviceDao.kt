package dev.pbaetz.hotspotautomation.data

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TriggerDeviceDao {
    @Query("SELECT * FROM trigger_devices WHERE active LIMIT 1")
    fun active(): Flow<TriggerDeviceEntity?>

    @Query("UPDATE trigger_devices SET active = 0 WHERE active")
    suspend fun deactivateAll()

    @Upsert
    suspend fun upsert(device: TriggerDeviceEntity)
}
