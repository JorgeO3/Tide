package com.example.tide.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.example.tide.data.entity.converters.QuickActionTypeConverter
import com.example.tide.data.entity.converters.ReminderPriorityConverter
import com.example.tide.data.entity.converters.ReminderTypeConverter
import java.time.Instant

@Entity(
    tableName = "reminders",
    indices = [
        Index(value = ["archived", "updatedAt"]),
        Index(value = ["type", "archived", "updatedAt"])
    ]
)
@TypeConverters(
    ReminderTypeConverter::class,
    ReminderPriorityConverter::class,
    QuickActionTypeConverter::class
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String?,
    val type: ReminderType,
    val enabled: Boolean,
    val archived: Boolean = false,
    val category: String,
    val priority: ReminderPriority,
    val createdAt: Instant,
    val updatedAt: Instant,
    val timezonePolicy: TimezonePolicy,
    val dueAt: Instant? = null,
    val tags: String? = null,
    val isSticky: Boolean = false,
    val quickActionType: QuickActionType? = null,
    val quickActionData: String? = null,
    val notificationSound: ReminderSound? = null
)

enum class ReminderType {
    ONE_SHOT,
    RECURRING
}

enum class ReminderPriority {
    NORMAL,
    IMPORTANT
}

enum class QuickActionType {
    URL,
    PHONE_DIAL,
    OPEN_APP_PACKAGE,
    SET_TIMER
}

enum class ReminderSound {
    DEFAULT,
    CHIME,
    BELL,
    ALERT
}

enum class TimezonePolicy {
    WALL_CLOCK_LOCAL,
    ABSOLUTE_INSTANT
}
