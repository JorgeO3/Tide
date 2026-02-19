package com.example.tide.data.entity.converters

import com.example.tide.data.entity.AdvancedRecurrenceType
import androidx.room.TypeConverter
import com.example.tide.data.entity.DayOfWeek
import com.example.tide.data.entity.RecurrenceRule
import com.example.tide.data.entity.RecurrenceUnit
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.QuickActionType
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.ReminderSound
import com.example.tide.data.entity.TimezonePolicy
import java.time.Instant
import java.time.LocalTime

class ReminderTypeConverter {
    @TypeConverter
    fun fromReminderType(value: ReminderType): String = value.name
    
    @TypeConverter
    fun toReminderType(value: String): ReminderType = ReminderType.valueOf(value)
}

class ReminderPriorityConverter {
    @TypeConverter
    fun fromReminderPriority(value: ReminderPriority): String = value.name
    
    @TypeConverter
    fun toReminderPriority(value: String): ReminderPriority = ReminderPriority.valueOf(value)
}

class ReminderSoundConverter {
    @TypeConverter
    fun fromReminderSound(value: ReminderSound?): String? = value?.name

    @TypeConverter
    fun toReminderSound(value: String?): ReminderSound? {
        val normalized = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { ReminderSound.valueOf(normalized) }.getOrNull()
    }
}

class QuickActionTypeConverter {
    @TypeConverter
    fun fromQuickActionType(value: QuickActionType?): String? = value?.name

    @TypeConverter
    fun toQuickActionType(value: String?): QuickActionType? {
        val normalized = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val canonical = when (normalized.uppercase()) {
            "OPEN_URL" -> QuickActionType.URL.name
            "CALL" -> QuickActionType.PHONE_DIAL.name
            "OPEN_APP" -> QuickActionType.OPEN_APP_PACKAGE.name
            else -> normalized
        }
        return runCatching { QuickActionType.valueOf(canonical) }.getOrNull()
    }
}

class TimezonePolicyConverter {
    @TypeConverter
    fun fromTimezonePolicy(value: TimezonePolicy): String = value.name
    
    @TypeConverter
    fun toTimezonePolicy(value: String): TimezonePolicy = TimezonePolicy.valueOf(value)
}

class RecurrenceRuleConverter {
    @TypeConverter
    fun fromRecurrenceRule(rule: RecurrenceRule): String {
        val byDay = rule.byDay?.joinToString(",").orEmpty()
        val dayOfMonth = rule.dayOfMonth?.toString().orEmpty()
        val monthOfYear = rule.monthOfYear?.toString().orEmpty()
        val endDate = rule.endDate.orEmpty()
        val advancedType = rule.advancedType?.name.orEmpty()
        val nthWeekday = rule.nthWeekday?.name.orEmpty()
        val nthWeek = rule.nthWeek?.toString().orEmpty()
        return "${rule.interval}|${rule.unit}|$byDay|$dayOfMonth|$monthOfYear|$endDate|$advancedType|$nthWeekday|$nthWeek"
    }
    
    @TypeConverter
    fun toRecurrenceRule(value: String): RecurrenceRule {
        val parts = value.split("|")
        val byDay = parts.getOrNull(2).takeIf { !it.isNullOrEmpty() && it != "null" }
            ?.split(",")
            ?.filter { it.isNotBlank() && it != "null" }
            ?.map { DayOfWeek.valueOf(it) }
            ?.takeIf { it.isNotEmpty() }
        val advancedType = parts.getOrNull(6)
            .takeIf { !it.isNullOrEmpty() && it != "null" }
            ?.let { AdvancedRecurrenceType.valueOf(it) }
        val nthWeekday = parts.getOrNull(7)
            .takeIf { !it.isNullOrEmpty() && it != "null" }
            ?.let { DayOfWeek.valueOf(it) }
        return RecurrenceRule(
            interval = parts.getOrNull(0)?.toIntOrNull() ?: 1,
            unit = parts.getOrNull(1)?.let { RecurrenceUnit.valueOf(it) } ?: RecurrenceUnit.MONTHLY,
            byDay = byDay,
            dayOfMonth = parts.getOrNull(3).takeIf { !it.isNullOrEmpty() && it != "null" }?.toIntOrNull(),
            monthOfYear = parts.getOrNull(4).takeIf { !it.isNullOrEmpty() && it != "null" }?.toIntOrNull(),
            endDate = parts.getOrNull(5).takeIf { !it.isNullOrEmpty() && it != "null" },
            advancedType = advancedType,
            nthWeekday = nthWeekday,
            nthWeek = parts.getOrNull(8).takeIf { !it.isNullOrEmpty() && it != "null" }?.toIntOrNull()
        )
    }
}

class InstantConverter {
    @TypeConverter
    fun fromInstant(instant: Instant?): Long? = instant?.toEpochMilli()
    
    @TypeConverter
    fun toInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)
}

class LocalTimeConverter {
    @TypeConverter
    fun fromLocalTime(time: LocalTime): String = time.toString()
    
    @TypeConverter
    fun toLocalTime(value: String): LocalTime = LocalTime.parse(value)
}

class DayOfWeekConverter {
    @TypeConverter
    fun fromDayOfWeek(day: DayOfWeek): String = day.name
    
    @TypeConverter
    fun toDayOfWeek(value: String): DayOfWeek = DayOfWeek.valueOf(value)
}

class RecurrenceUnitConverter {
    @TypeConverter
    fun fromRecurrenceUnit(unit: RecurrenceUnit): String = unit.name
    
    @TypeConverter
    fun toRecurrenceUnit(value: String): RecurrenceUnit = RecurrenceUnit.valueOf(value)
}

class LongListConverter {
    @TypeConverter
    fun fromLongList(values: List<Long>?): String? = values?.joinToString(",")

    @TypeConverter
    fun toLongList(value: String?): List<Long>? =
        value
            ?.takeIf { it.isNotBlank() }
            ?.split(",")
            ?.map { it.toLong() }
}
