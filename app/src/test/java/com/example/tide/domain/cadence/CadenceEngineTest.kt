package com.example.tide.domain.cadence

import com.example.tide.data.entity.CadencePresetType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.temporal.ChronoUnit

class CadenceEngineTest {
    private val engine = CadenceEngine()
    
    @Test
    fun testGentleCadence() {
        val dueTime = Instant.now().plus(30, ChronoUnit.DAYS)
        val notifications = engine.generateNotificationTimes(dueTime, CadencePresetType.GENTLE)
        
        assertEquals(4, notifications.size)
        assertEquals(dueTime.minus(30, ChronoUnit.DAYS), notifications[0])
        assertEquals(dueTime.minus(7, ChronoUnit.DAYS), notifications[1])
        assertEquals(dueTime.minus(1, ChronoUnit.DAYS), notifications[2])
        assertEquals(dueTime, notifications[3])
    }
    
    @Test
    fun testNormalCadence() {
        val dueTime = Instant.now().plus(7, ChronoUnit.DAYS)
        val notifications = engine.generateNotificationTimes(dueTime, CadencePresetType.NORMAL)
        
        assertEquals(4, notifications.size)
        assertEquals(dueTime.minus(7, ChronoUnit.DAYS), notifications[0])
        assertEquals(dueTime.minus(3, ChronoUnit.DAYS), notifications[1])
        assertEquals(dueTime.minus(1, ChronoUnit.DAYS), notifications[2])
        assertEquals(dueTime, notifications[3])
    }
    
    @Test
    fun testStrictCadence() {
        val dueTime = Instant.now().plus(30, ChronoUnit.DAYS)
        val notifications = engine.generateNotificationTimes(dueTime, CadencePresetType.STRICT)
        
        assertEquals(8, notifications.size)
        assertEquals(dueTime.minus(30, ChronoUnit.DAYS), notifications[0])
        assertEquals(dueTime.minus(14, ChronoUnit.DAYS), notifications[1])
        assertEquals(dueTime.minus(7, ChronoUnit.DAYS), notifications[2])
        assertEquals(dueTime.minus(3, ChronoUnit.DAYS), notifications[3])
        assertEquals(dueTime.minus(1, ChronoUnit.DAYS), notifications[4])
        assertEquals(dueTime.minus(12, ChronoUnit.HOURS), notifications[5])
        assertEquals(dueTime.minus(1, ChronoUnit.HOURS), notifications[6])
        assertEquals(dueTime, notifications[7])
    }
    
    @Test
    fun testCustomCadence() {
        val dueTime = Instant.now().plus(10, ChronoUnit.DAYS)
        val customOffsets = listOf(
            ChronoUnit.DAYS.getDuration().multipliedBy(-5).toMillis(),
            ChronoUnit.DAYS.getDuration().multipliedBy(-1).toMillis()
        )
        val notifications = engine.generateNotificationTimes(dueTime, CadencePresetType.CUSTOM, customOffsets)
        
        assertEquals(3, notifications.size)
        assertEquals(dueTime.minus(5, ChronoUnit.DAYS), notifications[0])
        assertEquals(dueTime.minus(1, ChronoUnit.DAYS), notifications[1])
        assertEquals(dueTime, notifications[2])
    }
    
    @Test
    fun testAntiSpamGuardrails() {
        val dueTime = Instant.now().plus(1, ChronoUnit.DAYS)
        val frequentNotifications = (0 until 10).map { 
            dueTime.minus(it.toLong(), ChronoUnit.HOURS)
        }.reversed()
        
        val filtered = engine.applyAntiSpamGuardrails(frequentNotifications, maxPerDay = 3, minIntervalHours = 2)
        
        assertEquals(3, filtered.size)
        assertEquals(frequentNotifications[0], filtered[0])
        assertEquals(frequentNotifications[2], filtered[1])
        assertEquals(frequentNotifications[9], filtered[2])
    }
}
