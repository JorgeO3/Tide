package com.example.tide.settings

import java.time.LocalTime

object QuietHoursPolicy {
    fun isWithinQuietHours(
        candidate: LocalTime,
        start: LocalTime,
        end: LocalTime
    ): Boolean {
        return if (start <= end) {
            candidate >= start && candidate < end
        } else {
            candidate >= start || candidate < end
        }
    }

    fun nextEndTime(
        now: java.time.Instant,
        zoneId: java.time.ZoneId,
        start: LocalTime,
        end: LocalTime
    ): java.time.Instant {
        val zonedNow = now.atZone(zoneId)
        val todayEnd = zonedNow.toLocalDate().atTime(end).atZone(zoneId)
        return if (isWithinQuietHours(zonedNow.toLocalTime(), start, end)) {
            if (todayEnd.isAfter(zonedNow)) todayEnd.toInstant()
            else todayEnd.plusDays(1).toInstant()
        } else {
            zonedNow.toInstant()
        }
    }
}
