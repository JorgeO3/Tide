package com.example.tide.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(
    tableName = "scheduled_instances",
    foreignKeys = [
        ForeignKey(
            entity = ReminderEntity::class,
            parentColumns = ["id"],
            childColumns = ["reminderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["reminderId", "scheduledAt"]),
        Index(value = ["status", "scheduledAt"])
    ]
)
data class ScheduledInstanceEntity(
    @PrimaryKey val instanceId: String,
    val reminderId: String,
    val scheduledAt: Instant,
    val kind: InstanceKind,
    val status: InstanceStatus
)

enum class InstanceKind {
    PRE_ALERT,
    DUE,
    FOLLOW_UP
}

enum class InstanceStatus {
    SCHEDULED,
    FIRED,
    DONE,
    SNOOZED,
    CANCELED
}
