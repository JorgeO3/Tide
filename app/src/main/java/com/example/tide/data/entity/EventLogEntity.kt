package com.example.tide.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(
    tableName = "event_logs",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["reminderId", "eventType", "timestamp"])
    ]
)
data class EventLogEntity(
    @PrimaryKey val id: String,
    val timestamp: Instant,
    val reminderId: String?,
    val instanceId: String?,
    val eventType: EventType,
    val metadata: String?
)

enum class EventType {
    SCHEDULE_SET,
    ALARM_FIRED,
    NOTIF_POSTED,
    OPENED,
    DONE,
    SNOOZE,
    CANCELED,
    RESCHEDULE_BOOT,
    RESCHEDULE_TZ,
    AUDIT_RUN
}
