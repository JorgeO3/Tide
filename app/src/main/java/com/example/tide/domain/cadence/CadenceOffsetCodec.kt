package com.example.tide.domain.cadence

import java.time.temporal.ChronoUnit

object CadenceOffsetCodec {
    const val DEFAULT_ONE_SHOT = "-7d,-3d,-1d,0h"
    const val DEFAULT_MONTHLY = "-7d,-3d,-1d,0h"
    const val DEFAULT_YEARLY = "-30d,-14d,-7d,-3d,-1d,-12h,-1h,0h"

    fun parse(input: String): List<Long>? {
        val normalized = input.trim()
        if (normalized.isBlank()) return null
        val values = normalized.split(",")
            .mapNotNull { token ->
                parseToken(token.trim())
            }
            .distinct()
            .sorted()
        return values.takeIf { it.isNotEmpty() }
    }

    fun format(values: List<Long>): String {
        return values.sorted().joinToString(",") { value ->
            when {
                value % ChronoUnit.DAYS.duration.toMillis() == 0L -> {
                    "${value / ChronoUnit.DAYS.duration.toMillis()}d"
                }
                value % ChronoUnit.HOURS.duration.toMillis() == 0L -> {
                    "${value / ChronoUnit.HOURS.duration.toMillis()}h"
                }
                else -> "${value / ChronoUnit.MINUTES.duration.toMillis()}m"
            }
        }
    }

    private fun parseToken(token: String): Long? {
        if (token.isBlank()) return null
        val match = TOKEN.matchEntire(token) ?: return null
        val rawValue = match.groupValues[1].toLongOrNull() ?: return null
        val unit = match.groupValues[2].lowercase()
        val multiplier = when (unit) {
            "d" -> ChronoUnit.DAYS.duration.toMillis()
            "h" -> ChronoUnit.HOURS.duration.toMillis()
            "m" -> ChronoUnit.MINUTES.duration.toMillis()
            else -> return null
        }
        return rawValue * multiplier
    }

    private val TOKEN = Regex("([+-]?\\d+)([dhmDHM])")
}
