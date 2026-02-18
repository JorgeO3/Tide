package com.example.tide.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.example.tide.data.entity.converters.RecurrenceRuleConverter
import java.time.LocalTime

@Entity(
    tableName = "schedules",
    foreignKeys = [
        ForeignKey(
            entity = ReminderEntity::class,
            parentColumns = ["id"],
            childColumns = ["reminderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["reminderId"], unique = true)]
)
@TypeConverters(RecurrenceRuleConverter::class)
data class ScheduleEntity(
    @PrimaryKey val id: String,
    val reminderId: String,
    val recurrenceRule: RecurrenceRule,
    val timeOfDay: LocalTime,
    val allDay: Boolean
)

data class RecurrenceRule(
    val interval: Int,
    val unit: RecurrenceUnit,
    val byDay: List<DayOfWeek>?,
    val dayOfMonth: Int?,
    val monthOfYear: Int?,
    val endDate: String?,
    val advancedType: AdvancedRecurrenceType? = null,
    val nthWeekday: DayOfWeek? = null,
    val nthWeek: Int? = null
)

enum class RecurrenceUnit {
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY
}

enum class DayOfWeek {
    MONDAY,
    TUESDAY,
    WEDNESDAY,
    THURSDAY,
    FRIDAY,
    SATURDAY,
    SUNDAY
}

enum class AdvancedRecurrenceType {
    WEEKDAYS_ONLY,
    LAST_DAY_OF_MONTH,
    LAST_BUSINESS_DAY,
    NTH_WEEKDAY_OF_MONTH
}
