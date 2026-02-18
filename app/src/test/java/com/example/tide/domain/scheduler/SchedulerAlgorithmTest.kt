package com.example.tide.domain.scheduler

import com.example.tide.data.entity.InstanceKind
import com.example.tide.data.entity.InstanceStatus
import com.example.tide.data.entity.CadencePresetType
import com.example.tide.data.entity.RecurrenceRule
import com.example.tide.data.entity.RecurrenceUnit
import com.example.tide.data.entity.ScheduledInstanceEntity
import com.example.tide.data.entity.TimezonePolicy
import com.example.tide.domain.cadence.CadenceEngine
import com.example.tide.domain.recurrence.RecurrenceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

class SchedulerAlgorithmTest {
    private val algorithm = SchedulerAlgorithm(RecurrenceEngine(), CadenceEngine())
    
    @Test
    fun testGenerateOneShotInstances() {
        val reminderId = UUID.randomUUID().toString()
        val startTime = Instant.now().plus(10, ChronoUnit.DAYS)
        
        val instances = algorithm.generateScheduledInstances(
            reminderId = reminderId,
            startTime = startTime,
            recurrenceRule = null,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            cadencePresetType = com.example.tide.data.entity.CadencePresetType.NORMAL,
            customOffsets = null,
            rollingWindowDays = 90
        )
        
        assertEquals(4, instances.size)
        assertEquals(InstanceKind.PRE_ALERT, instances[0].kind)
        assertEquals(InstanceKind.PRE_ALERT, instances[1].kind)
        assertEquals(InstanceKind.PRE_ALERT, instances[2].kind)
        assertEquals(InstanceKind.DUE, instances[3].kind)
        assertEquals(InstanceStatus.SCHEDULED, instances[0].status)
    }
    
    @Test
    fun testDiffScheduledInstances() {
        val base = Instant.parse("2026-01-01T00:00:00Z")
        val currentInstances = listOf(
            ScheduledInstanceEntity(
                instanceId = "1",
                reminderId = "reminder1",
                scheduledAt = base.plus(1, ChronoUnit.DAYS),
                kind = InstanceKind.PRE_ALERT,
                status = InstanceStatus.SCHEDULED
            ),
            ScheduledInstanceEntity(
                instanceId = "2",
                reminderId = "reminder1",
                scheduledAt = base.plus(2, ChronoUnit.DAYS),
                kind = InstanceKind.DUE,
                status = InstanceStatus.SCHEDULED
            )
        )
        
        val desiredInstances = listOf(
            ScheduledInstanceEntity(
                instanceId = "2",
                reminderId = "reminder1",
                scheduledAt = base.plus(2, ChronoUnit.DAYS),
                kind = InstanceKind.DUE,
                status = InstanceStatus.SCHEDULED
            ),
            ScheduledInstanceEntity(
                instanceId = "3",
                reminderId = "reminder1",
                scheduledAt = base.plus(3, ChronoUnit.DAYS),
                kind = InstanceKind.FOLLOW_UP,
                status = InstanceStatus.SCHEDULED
            )
        )
        
        val diffResult = algorithm.diffScheduledInstances(currentInstances, desiredInstances)
        
        assertEquals(1, diffResult.toSchedule.size)
        assertEquals("3", diffResult.toSchedule[0].instanceId)
        
        assertEquals(1, diffResult.toCancel.size)
        assertEquals("1", diffResult.toCancel[0].instanceId)
        
        assertEquals(0, diffResult.toUpdate.size)
    }
    
    @Test
    fun testDiffWithUpdates() {
        val currentInstances = listOf(
            ScheduledInstanceEntity(
                instanceId = "1",
                reminderId = "reminder1",
                scheduledAt = Instant.now().plus(1, ChronoUnit.DAYS),
                kind = InstanceKind.PRE_ALERT,
                status = InstanceStatus.SCHEDULED
            )
        )
        
        val desiredInstances = listOf(
            ScheduledInstanceEntity(
                instanceId = "1",
                reminderId = "reminder1",
                scheduledAt = Instant.now().plus(2, ChronoUnit.DAYS), // Changed time
                kind = InstanceKind.PRE_ALERT,
                status = InstanceStatus.SCHEDULED
            )
        )
        
        val diffResult = algorithm.diffScheduledInstances(currentInstances, desiredInstances)
        
        assertEquals(0, diffResult.toSchedule.size)
        assertEquals(0, diffResult.toCancel.size)
        assertEquals(1, diffResult.toUpdate.size)
        assertEquals("1", diffResult.toUpdate[0].instanceId)
    }

    @Test
    fun testOneShotPastReminderDoesNotScheduleFutureWork() {
        val instances = algorithm.generateScheduledInstances(
            reminderId = "past-reminder",
            startTime = Instant.now().minus(10, ChronoUnit.DAYS),
            recurrenceRule = null,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            cadencePresetType = com.example.tide.data.entity.CadencePresetType.NORMAL,
            customOffsets = null,
            rollingWindowDays = 30
        )

        assertEquals(0, instances.size)
    }

    @Test
    fun testRecurringSchedulesOnlyInsideRollingWindow() {
        val windowDays = 5
        val now = Instant.now()
        val instances = algorithm.generateScheduledInstances(
            reminderId = "recurring-reminder",
            startTime = now.minus(2, ChronoUnit.DAYS),
            recurrenceRule = RecurrenceRule(
                interval = 1,
                unit = RecurrenceUnit.DAILY,
                byDay = null,
                dayOfMonth = null,
                monthOfYear = null,
                endDate = null
            ),
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            cadencePresetType = com.example.tide.data.entity.CadencePresetType.NORMAL,
            customOffsets = null,
            rollingWindowDays = windowDays
        )

        val windowEnd = now.plus(windowDays.toLong(), ChronoUnit.DAYS)
        assertTrue(instances.isNotEmpty())
        assertTrue(instances.all { !it.scheduledAt.isBefore(now) && !it.scheduledAt.isAfter(windowEnd) })
    }

    @Test
    fun testAntiSpamAppliedDuringSchedulingForDenseCustomCadence() {
        val startTime = Instant.now().plus(2, ChronoUnit.HOURS)
        val instances = algorithm.generateScheduledInstances(
            reminderId = "dense-custom",
            startTime = startTime,
            recurrenceRule = null,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            cadencePresetType = CadencePresetType.CUSTOM,
            customOffsets = listOf(
                ChronoUnit.MINUTES.duration.multipliedBy(-30).toMillis(),
                ChronoUnit.MINUTES.duration.multipliedBy(-20).toMillis(),
                ChronoUnit.MINUTES.duration.multipliedBy(-10).toMillis(),
                ChronoUnit.MINUTES.duration.multipliedBy(-5).toMillis()
            ),
            rollingWindowDays = 1
        )

        assertTrue(instances.size <= 4)
        assertTrue(instances.any { it.kind == InstanceKind.DUE })
    }
}
