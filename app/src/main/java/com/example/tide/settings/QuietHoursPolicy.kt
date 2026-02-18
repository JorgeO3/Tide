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

    /**
     * Returns the next instant at which quiet hours end, evaluated against [candidate].
     * Use this when you already know [candidate] falls within quiet hours and need to
     * reschedule to the end of the quiet window. Passing [candidate] (rather than `now`)
     * avoids a TOCTOU race where `now` is not in quiet hours but the candidate is.
     */
    fun nextEndTime(
        candidate: java.time.Instant,
        zoneId: java.time.ZoneId,
        start: LocalTime,
        end: LocalTime
    ): java.time.Instant {
        val zonedCandidate = candidate.atZone(zoneId)
        val candidateEnd = zonedCandidate.toLocalDate().atTime(end).atZone(zoneId)
        return if (candidateEnd.isAfter(zonedCandidate)) candidateEnd.toInstant()
        else candidateEnd.plusDays(1).toInstant()
    }
}
