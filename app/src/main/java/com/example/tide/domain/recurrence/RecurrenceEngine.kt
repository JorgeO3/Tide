package com.example.tide.domain.recurrence

import com.example.tide.data.entity.AdvancedRecurrenceType
import com.example.tide.data.entity.DayOfWeek
import com.example.tide.data.entity.RecurrenceRule
import com.example.tide.data.entity.RecurrenceUnit
import com.example.tide.data.entity.TimezonePolicy
import java.time.*
import java.time.temporal.TemporalAdjusters

class RecurrenceEngine {
    fun generateOccurrences(
        startDate: LocalDate,
        recurrenceRule: RecurrenceRule,
        timezonePolicy: TimezonePolicy,
        timeOfDay: LocalTime,
        count: Int = 20
    ): List<ZonedDateTime> {
        val occurrences = mutableListOf<ZonedDateTime>()
        val calculationZone = when (timezonePolicy) {
            TimezonePolicy.WALL_CLOCK_LOCAL -> ZoneId.systemDefault()
            TimezonePolicy.ABSOLUTE_INSTANT -> ZoneOffset.UTC
        }
        val outputZone = ZoneId.systemDefault()
        var currentDate = startDate

        repeat(count) {
            val occurrence = currentDate.atTime(timeOfDay).atZone(calculationZone)
            occurrences.add(
                when (timezonePolicy) {
                    TimezonePolicy.WALL_CLOCK_LOCAL -> occurrence
                    TimezonePolicy.ABSOLUTE_INSTANT -> occurrence.withZoneSameInstant(outputZone)
                }
            )
            currentDate = getNextOccurrence(currentDate, recurrenceRule)
        }

        return occurrences
    }

    fun generateOccurrencesInRange(
        startDate: LocalDate,
        recurrenceRule: RecurrenceRule,
        timezonePolicy: TimezonePolicy,
        timeOfDay: LocalTime,
        rangeStart: Instant,
        rangeEnd: Instant,
        maxIterations: Int = 5000
    ): List<ZonedDateTime> {
        val calculationZone = when (timezonePolicy) {
            TimezonePolicy.WALL_CLOCK_LOCAL -> ZoneId.systemDefault()
            TimezonePolicy.ABSOLUTE_INSTANT -> ZoneOffset.UTC
        }
        val outputZone = ZoneId.systemDefault()
        val occurrences = mutableListOf<ZonedDateTime>()
        var currentDate = startDate
        var iterations = 0

        while (iterations < maxIterations) {
            val occurrence = currentDate.atTime(timeOfDay).atZone(calculationZone)
            val instant = occurrence.toInstant()

            if (instant.isAfter(rangeEnd)) {
                break
            }
            if (!instant.isBefore(rangeStart)) {
                occurrences.add(
                    when (timezonePolicy) {
                        TimezonePolicy.WALL_CLOCK_LOCAL -> occurrence
                        TimezonePolicy.ABSOLUTE_INSTANT -> occurrence.withZoneSameInstant(outputZone)
                    }
                )
            }

            val nextDate = getNextOccurrence(currentDate, recurrenceRule)
            if (!nextDate.isAfter(currentDate)) {
                break
            }
            currentDate = nextDate
            iterations++
        }

        return occurrences
    }
    
    private fun getNextOccurrence(currentDate: LocalDate, rule: RecurrenceRule): LocalDate {
        rule.advancedType?.let { advancedType ->
            return when (advancedType) {
                AdvancedRecurrenceType.WEEKDAYS_ONLY -> {
                    // Always advance exactly one business day ("every weekday").
                    // The interval field is intentionally ignored for this advanced type.
                    var candidate = currentDate.plusDays(1)
                    while (candidate.dayOfWeek == java.time.DayOfWeek.SATURDAY ||
                        candidate.dayOfWeek == java.time.DayOfWeek.SUNDAY
                    ) {
                        candidate = candidate.plusDays(1)
                    }
                    candidate
                }
                AdvancedRecurrenceType.LAST_DAY_OF_MONTH -> {
                    currentDate.plusMonths(rule.interval.toLong().coerceAtLeast(1))
                        .with(TemporalAdjusters.lastDayOfMonth())
                }
                AdvancedRecurrenceType.LAST_BUSINESS_DAY -> {
                    val lastDay = currentDate.plusMonths(rule.interval.toLong().coerceAtLeast(1))
                        .with(TemporalAdjusters.lastDayOfMonth())
                    when (lastDay.dayOfWeek) {
                        java.time.DayOfWeek.SATURDAY -> lastDay.minusDays(1)
                        java.time.DayOfWeek.SUNDAY -> lastDay.minusDays(2)
                        else -> lastDay
                    }
                }
                AdvancedRecurrenceType.NTH_WEEKDAY_OF_MONTH -> {
                    val nextMonth = currentDate.plusMonths(rule.interval.toLong().coerceAtLeast(1))
                    val weekday = rule.nthWeekday?.let(::mapDayOfWeek)
                        ?: currentDate.dayOfWeek
                    val nth = rule.nthWeek?.coerceIn(1, 5) ?: 1
                    val candidate = nextMonth.with(TemporalAdjusters.dayOfWeekInMonth(nth, weekday))
                    if (candidate.month == nextMonth.month) {
                        candidate
                    } else {
                        nextMonth.with(TemporalAdjusters.lastInMonth(weekday))
                    }
                }
            }
        }

        return when (rule.unit) {
            RecurrenceUnit.DAILY -> currentDate.plusDays(rule.interval.toLong())
            RecurrenceUnit.WEEKLY -> {
                val weeksToAdd = rule.interval
                val base = currentDate.plusWeeks(weeksToAdd.toLong())
                rule.byDay?.firstOrNull()?.let { dayOfWeek ->
                    // Snap to the target weekday within the advanced week to avoid drift.
                    base.with(TemporalAdjusters.nextOrSame(mapDayOfWeek(dayOfWeek)))
                } ?: base
            }
            RecurrenceUnit.MONTHLY -> {
                if (rule.dayOfMonth != null) {
                    // Specific day of month
                    val nextMonth = currentDate.plusMonths(rule.interval.toLong())
                    val targetDay = rule.dayOfMonth.coerceAtMost(nextMonth.lengthOfMonth())
                    nextMonth.withDayOfMonth(targetDay)
                } else {
                    // Same day of month (monthiversary)
                    val nextMonth = currentDate.plusMonths(rule.interval.toLong())
                    val targetDay = currentDate.dayOfMonth.coerceAtMost(nextMonth.lengthOfMonth())
                    nextMonth.withDayOfMonth(targetDay)
                }
            }
            RecurrenceUnit.YEARLY -> {
                if (rule.monthOfYear != null && rule.dayOfMonth != null) {
                    // Specific date (e.g., birthday)
                    val nextYear = currentDate.plusYears(rule.interval.toLong())
                    val targetMonth = Month.of(rule.monthOfYear)
                    val targetDay = rule.dayOfMonth.coerceAtMost(
                        nextYear.withMonth(targetMonth.value).lengthOfMonth()
                    )
                    nextYear.withMonth(targetMonth.value).withDayOfMonth(targetDay)
                } else {
                    // Same month and day (anniversary)
                    val nextYear = currentDate.plusYears(rule.interval.toLong())
                    val targetMonth = currentDate.month
                    val targetDay = currentDate.dayOfMonth.coerceAtMost(
                        nextYear.withMonth(targetMonth.value).lengthOfMonth()
                    )
                    nextYear.withMonth(targetMonth.value).withDayOfMonth(targetDay)
                }
            }
        }
    }
    
    private fun mapDayOfWeek(day: DayOfWeek): java.time.DayOfWeek {
        return when (day) {
            DayOfWeek.MONDAY -> java.time.DayOfWeek.MONDAY
            DayOfWeek.TUESDAY -> java.time.DayOfWeek.TUESDAY
            DayOfWeek.WEDNESDAY -> java.time.DayOfWeek.WEDNESDAY
            DayOfWeek.THURSDAY -> java.time.DayOfWeek.THURSDAY
            DayOfWeek.FRIDAY -> java.time.DayOfWeek.FRIDAY
            DayOfWeek.SATURDAY -> java.time.DayOfWeek.SATURDAY
            DayOfWeek.SUNDAY -> java.time.DayOfWeek.SUNDAY
        }
    }
    
    fun handleLeapDay(date: LocalDate): LocalDate {
        return if (date.month == Month.FEBRUARY && date.dayOfMonth == 29) {
            date.withDayOfMonth(28)
        } else {
            date
        }
    }
    
    fun getAdvancedOccurrence(
        currentDate: LocalDate,
        rule: RecurrenceRule,
        advancedType: AdvancedRecurrenceType
    ): LocalDate {
        return getNextOccurrence(
            currentDate = currentDate,
            rule = rule.copy(advancedType = advancedType)
        )
    }
}
