package com.example.tide.domain.recurrence

import com.example.tide.data.entity.RecurrenceRule
import com.example.tide.data.entity.RecurrenceUnit
import com.example.tide.data.entity.TimezonePolicy
import io.kotest.matchers.shouldBe
import io.kotest.matchers.collections.shouldHaveSize
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

class RecurrenceEngineStressTest {

    private val engine = RecurrenceEngine()

    @Test
    fun `generate 100 daily occurrences and verify continuity`() {
        val start = LocalDate.of(2024, 1, 1)
        val time = LocalTime.of(8, 0)
        val rule = RecurrenceRule(
            interval = 1,
            unit = RecurrenceUnit.DAILY,
            byDay = null,
            dayOfMonth = null,
            monthOfYear = null,
            endDate = null,
            advancedType = null,
            nthWeekday = null,
            nthWeek = null
        )

        val occurrences = engine.generateOccurrences(
            startDate = start,
            recurrenceRule = rule,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            timeOfDay = time,
            count = 100
        )

        occurrences shouldHaveSize 100
        
        // Verify last occurrence
        val last = occurrences.last()
        val expectedDate = start.plus(99, ChronoUnit.DAYS)
        last.toLocalDate() shouldBe expectedDate
        last.toLocalTime() shouldBe time
        
        // Verify gap consistency
        for (i in 1 until occurrences.size) {
            val prev = occurrences[i-1].toLocalDate()
            val current = occurrences[i].toLocalDate()
            ChronoUnit.DAYS.between(prev, current) shouldBe 1
        }
    }
}
