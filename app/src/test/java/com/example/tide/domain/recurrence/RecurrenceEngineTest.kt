package com.example.tide.domain.recurrence

import com.example.tide.data.entity.AdvancedRecurrenceType
import com.example.tide.data.entity.DayOfWeek
import com.example.tide.data.entity.RecurrenceRule
import com.example.tide.data.entity.RecurrenceUnit
import com.example.tide.data.entity.TimezonePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.ZoneId

class RecurrenceEngineTest {
    private val engine = RecurrenceEngine()
    
    @Test
    fun testDailyRecurrence() {
        val startDate = LocalDate.of(2023, 1, 1)
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.DAILY,
            byDay = null,
            dayOfMonth = null,
            monthOfYear = null,
            endDate = null
        )
        
        val occurrences = engine.generateOccurrences(startDate, rule, com.example.tide.data.entity.TimezonePolicy.WALL_CLOCK_LOCAL, java.time.LocalTime.NOON, 5)
        
        assertEquals(5, occurrences.size)
        assertEquals(LocalDate.of(2023, 1, 1), occurrences[0].toLocalDate())
        assertEquals(LocalDate.of(2023, 1, 2), occurrences[1].toLocalDate())
        assertEquals(LocalDate.of(2023, 1, 3), occurrences[2].toLocalDate())
    }
    
    @Test
    fun testWeeklyRecurrence() {
        val startDate = LocalDate.of(2023, 1, 2) // Monday
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.WEEKLY,
            byDay = listOf(DayOfWeek.MONDAY),
            dayOfMonth = null,
            monthOfYear = null,
            endDate = null
        )
        
        val occurrences = engine.generateOccurrences(startDate, rule, com.example.tide.data.entity.TimezonePolicy.WALL_CLOCK_LOCAL, java.time.LocalTime.NOON, 4)
        
        assertEquals(4, occurrences.size)
        assertEquals(LocalDate.of(2023, 1, 2), occurrences[0].toLocalDate())
        assertEquals(LocalDate.of(2023, 1, 9), occurrences[1].toLocalDate())
        assertEquals(LocalDate.of(2023, 1, 16), occurrences[2].toLocalDate())
    }
    
    @Test
    fun testMonthlyRecurrence() {
        val startDate = LocalDate.of(2023, 1, 15)
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.MONTHLY,
            byDay = null,
            dayOfMonth = 15,
            monthOfYear = null,
            endDate = null
        )
        
        val occurrences = engine.generateOccurrences(startDate, rule, com.example.tide.data.entity.TimezonePolicy.WALL_CLOCK_LOCAL, java.time.LocalTime.NOON, 4)
        
        assertEquals(4, occurrences.size)
        assertEquals(LocalDate.of(2023, 1, 15), occurrences[0].toLocalDate())
        assertEquals(LocalDate.of(2023, 2, 15), occurrences[1].toLocalDate())
        assertEquals(LocalDate.of(2023, 3, 15), occurrences[2].toLocalDate())
    }
    
    @Test
    fun testYearlyRecurrence() {
        val startDate = LocalDate.of(2023, 2, 28)
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.YEARLY,
            byDay = null,
            dayOfMonth = 28,
            monthOfYear = 2,
            endDate = null
        )
        
        val occurrences = engine.generateOccurrences(startDate, rule, com.example.tide.data.entity.TimezonePolicy.WALL_CLOCK_LOCAL, java.time.LocalTime.NOON, 4)
        
        assertEquals(4, occurrences.size)
        assertEquals(LocalDate.of(2023, 2, 28), occurrences[0].toLocalDate())
        assertEquals(LocalDate.of(2024, 2, 28), occurrences[1].toLocalDate())
        assertEquals(LocalDate.of(2025, 2, 28), occurrences[2].toLocalDate())
    }
    
    @Test
    fun testLeapDayHandling() {
        val leapDay = LocalDate.of(2024, 2, 29)
        val handled = engine.handleLeapDay(leapDay)
        
        // Should return Feb 28 for non-leap years
        assertEquals(LocalDate.of(2024, 2, 28), handled)
        
        val nonLeapDay = LocalDate.of(2023, 2, 28)
        val handledNonLeap = engine.handleLeapDay(nonLeapDay)
        
        // Should return same date for non-leap days
        assertEquals(nonLeapDay, handledNonLeap)
    }
    
    @Test
    fun testLastDayOfMonth() {
        val startDate = LocalDate.of(2023, 1, 31)
        val advancedOccurrence = engine.getAdvancedOccurrence(
            startDate,
            RecurrenceRule(
                interval = 1,
                unit = RecurrenceUnit.MONTHLY,
                byDay = null,
                dayOfMonth = null,
                monthOfYear = null,
                endDate = null
            ),
            AdvancedRecurrenceType.LAST_DAY_OF_MONTH
        )
        
        assertEquals(LocalDate.of(2023, 2, 28), advancedOccurrence)
    }

    @Test
    fun testMonthlyClampOnShortMonth() {
        val startDate = LocalDate.of(2023, 1, 31)
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.MONTHLY,
            byDay = null,
            dayOfMonth = 31,
            monthOfYear = null,
            endDate = null
        )

        val occurrences = engine.generateOccurrences(
            startDate = startDate,
            recurrenceRule = rule,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            timeOfDay = LocalTime.NOON,
            count = 3
        )

        assertEquals(LocalDate.of(2023, 1, 31), occurrences[0].toLocalDate())
        assertEquals(LocalDate.of(2023, 2, 28), occurrences[1].toLocalDate())
        assertEquals(LocalDate.of(2023, 3, 31), occurrences[2].toLocalDate())
    }

    @Test
    fun testYearlyLeapDayClampToFeb28() {
        val startDate = LocalDate.of(2024, 2, 29)
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.YEARLY,
            byDay = null,
            dayOfMonth = 29,
            monthOfYear = 2,
            endDate = null
        )

        val occurrences = engine.generateOccurrences(
            startDate = startDate,
            recurrenceRule = rule,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            timeOfDay = LocalTime.NOON,
            count = 3
        )

        assertEquals(LocalDate.of(2024, 2, 29), occurrences[0].toLocalDate())
        assertEquals(LocalDate.of(2025, 2, 28), occurrences[1].toLocalDate())
        assertEquals(LocalDate.of(2026, 2, 28), occurrences[2].toLocalDate())
    }

    @Test
    fun testLastBusinessDaySkipsWeekend() {
        val startDate = LocalDate.of(2023, 3, 15)
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.MONTHLY,
            byDay = null,
            dayOfMonth = null,
            monthOfYear = null,
            endDate = null
        )

        val next = engine.getAdvancedOccurrence(
            currentDate = startDate,
            rule = rule,
            advancedType = AdvancedRecurrenceType.LAST_BUSINESS_DAY
        )

        assertEquals(LocalDate.of(2023, 4, 28), next)
    }

    @Test
    fun testWeekdaysOnlySkipsWeekend() {
        val friday = LocalDate.of(2023, 9, 1)
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.DAILY,
            byDay = null,
            dayOfMonth = null,
            monthOfYear = null,
            endDate = null
        )

        val next = engine.getAdvancedOccurrence(
            currentDate = friday,
            rule = rule,
            advancedType = AdvancedRecurrenceType.WEEKDAYS_ONLY
        )

        assertEquals(LocalDate.of(2023, 9, 4), next)
    }

    @Test
    fun testGenerateOccurrencesInRangeRespectsWindow() {
        val zone = ZoneId.systemDefault()
        val startDate = LocalDate.of(2026, 1, 1)
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.WEEKLY,
            byDay = listOf(DayOfWeek.THURSDAY),
            dayOfMonth = null,
            monthOfYear = null,
            endDate = null
        )
        val rangeStart = LocalDate.of(2026, 1, 15).atStartOfDay(zone).toInstant()
        val rangeEnd = LocalDate.of(2026, 1, 31).atTime(23, 59).atZone(zone).toInstant()

        val occurrences = engine.generateOccurrencesInRange(
            startDate = startDate,
            recurrenceRule = rule,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            timeOfDay = LocalTime.NOON,
            rangeStart = rangeStart,
            rangeEnd = rangeEnd
        )

        assertEquals(3, occurrences.size)
        assertEquals(LocalDate.of(2026, 1, 15), occurrences[0].toLocalDate())
        assertEquals(LocalDate.of(2026, 1, 22), occurrences[1].toLocalDate())
        assertEquals(LocalDate.of(2026, 1, 29), occurrences[2].toLocalDate())
        assertTrue(occurrences.all { !it.toInstant().isBefore(rangeStart) && !it.toInstant().isAfter(rangeEnd) })
    }

    @Test
    fun testAdvancedRuleLastBusinessDayInOccurrenceGeneration() {
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.MONTHLY,
            byDay = null,
            dayOfMonth = null,
            monthOfYear = null,
            endDate = null,
            advancedType = AdvancedRecurrenceType.LAST_BUSINESS_DAY
        )
        val occurrences = engine.generateOccurrences(
            startDate = LocalDate.of(2026, 1, 30),
            recurrenceRule = rule,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            timeOfDay = LocalTime.NOON,
            count = 3
        )

        assertEquals(LocalDate.of(2026, 1, 30), occurrences[0].toLocalDate())
        assertEquals(LocalDate.of(2026, 2, 27), occurrences[1].toLocalDate())
        assertEquals(LocalDate.of(2026, 3, 31), occurrences[2].toLocalDate())
    }

    @Test
    fun testAdvancedRuleNthWeekdayInOccurrenceGeneration() {
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.MONTHLY,
            byDay = null,
            dayOfMonth = null,
            monthOfYear = null,
            endDate = null,
            advancedType = AdvancedRecurrenceType.NTH_WEEKDAY_OF_MONTH,
            nthWeekday = DayOfWeek.MONDAY,
            nthWeek = 2
        )
        val occurrences = engine.generateOccurrences(
            startDate = LocalDate.of(2026, 1, 12),
            recurrenceRule = rule,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            timeOfDay = LocalTime.NOON,
            count = 3
        )

        assertEquals(LocalDate.of(2026, 1, 12), occurrences[0].toLocalDate())
        assertEquals(LocalDate.of(2026, 2, 9), occurrences[1].toLocalDate())
        assertEquals(LocalDate.of(2026, 3, 9), occurrences[2].toLocalDate())
    }

    @Test
    fun testAdvancedRuleWeekdaysOnlyInOccurrenceGeneration() {
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.DAILY,
            byDay = null,
            dayOfMonth = null,
            monthOfYear = null,
            endDate = null,
            advancedType = AdvancedRecurrenceType.WEEKDAYS_ONLY
        )
        val occurrences = engine.generateOccurrences(
            startDate = LocalDate.of(2026, 1, 2),
            recurrenceRule = rule,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            timeOfDay = LocalTime.NOON,
            count = 3
        )

        assertEquals(LocalDate.of(2026, 1, 2), occurrences[0].toLocalDate())
        assertEquals(LocalDate.of(2026, 1, 5), occurrences[1].toLocalDate())
        assertEquals(LocalDate.of(2026, 1, 6), occurrences[2].toLocalDate())
    }
}
