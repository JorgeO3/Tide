package com.example.tide.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(
    tableName = "alarm_map",
    foreignKeys = [
        ForeignKey(
            entity = ScheduledInstanceEntity::class,
            parentColumns = ["instanceId"],
            childColumns = ["instanceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["instanceId"], unique = true)]
)
data class AlarmMapEntity(
    @PrimaryKey val id: String,
    val instanceId: String,
    val requestCode: Int,
    val pendingIntentKey: String,
    val scheduledAt: Instant
)