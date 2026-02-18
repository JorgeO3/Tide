package com.example.tide.domain.cadence

import com.example.tide.data.entity.CadencePresetType
import java.time.Instant
import java.time.temporal.ChronoUnit

class CadenceEngine {
    fun generateNotificationTimes(
        dueTime: Instant,
        presetType: CadencePresetType,
        customOffsets: List<Long>? = null
    ): List<Instant> {
        val offsetsMillis = when (presetType) {
            CadencePresetType.GENTLE -> listOf(
                ChronoUnit.DAYS.duration.multipliedBy(-30).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-7).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-1).toMillis(),
                0L
            )
            CadencePresetType.NORMAL -> listOf(
                ChronoUnit.DAYS.duration.multipliedBy(-7).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-3).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-1).toMillis(),
                0L
            )
            CadencePresetType.STRICT -> listOf(
                ChronoUnit.DAYS.duration.multipliedBy(-30).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-14).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-7).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-3).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-1).toMillis(),
                ChronoUnit.HOURS.duration.multipliedBy(-12).toMillis(),
                ChronoUnit.HOURS.duration.multipliedBy(-1).toMillis(),
                0L
            )
            CadencePresetType.CUSTOM -> (customOffsets ?: emptyList()) + 0L
        }
        
        return offsetsMillis
            .distinct()
            .map { offsetMillis ->
            dueTime.plusMillis(offsetMillis)
        }.sorted()
    }
    
    fun getLastWeekEscalation(dueTime: Instant): List<Instant> {
        return listOf(
            dueTime.minus(7, ChronoUnit.DAYS),
            dueTime.minus(3, ChronoUnit.DAYS),
            dueTime.minus(1, ChronoUnit.DAYS)
        )
    }
    
    fun applyAntiSpamGuardrails(
        notifications: List<Instant>,
        maxPerDay: Int = 3,
        minIntervalHours: Long = 2
    ): List<Instant> {
        if (notifications.isEmpty()) return notifications
        val sorted = notifications.sorted()
        val due = sorted.last()
        if (sorted.size <= maxPerDay) return sorted
        
        val filtered = mutableListOf<Instant>()
        val limitWithoutDue = (maxPerDay - 1).coerceAtLeast(1)
        var lastAdded = sorted.first()
        if (lastAdded != due) {
            filtered.add(lastAdded)
        }

        for (i in 1 until sorted.size) {
            val current = sorted[i]
            if (current == due) continue
            val hoursSinceLast = ChronoUnit.HOURS.between(lastAdded, current)
            
            if (hoursSinceLast >= minIntervalHours && filtered.size < limitWithoutDue) {
                filtered.add(current)
                lastAdded = current
            }
        }

        if (filtered.size < maxPerDay) {
            filtered.add(due)
        } else {
            filtered[filtered.lastIndex] = due
        }
        
        return filtered.distinct().sorted()
    }
}
