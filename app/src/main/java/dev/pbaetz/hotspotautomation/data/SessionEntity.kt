package dev.pbaetz.hotspotautomation.data

import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import java.util.UUID

/**
 * An ended Session.
 *
 * @property failureReason null unless [outcome] is a failure.
 */
@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = TriggerDeviceEntity::class,
            parentColumns = ["address"],
            childColumns = ["triggerDeviceAddress"]
        )
    ],
    indices = [Index("triggerDeviceAddress")]
)
data class SessionEntity(
    @PrimaryKey val id: UUID,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val triggerDeviceAddress: String,
    val outcome: StoredOutcome,
    val failureReason: SwitchFailure?
)

/** A row of the Session History together with the name of its Trigger Device. */
data class SessionWithDeviceName(@Embedded val session: SessionEntity, val triggerDeviceName: String)
