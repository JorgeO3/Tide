package com.example.tide.util

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object VoiceReminderParser {
    private val weekdayAliases = mapOf(
        "monday" to DayOfWeek.MONDAY,
        "mon" to DayOfWeek.MONDAY,
        "lunes" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY,
        "tue" to DayOfWeek.TUESDAY,
        "martes" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY,
        "wed" to DayOfWeek.WEDNESDAY,
        "miercoles" to DayOfWeek.WEDNESDAY,
        "miércoles" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY,
        "thu" to DayOfWeek.THURSDAY,
        "jueves" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY,
        "fri" to DayOfWeek.FRIDAY,
        "viernes" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY,
        "sat" to DayOfWeek.SATURDAY,
        "sabado" to DayOfWeek.SATURDAY,
        "sábado" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY,
        "sun" to DayOfWeek.SUNDAY,
        "domingo" to DayOfWeek.SUNDAY
    )

    private val timeRegex = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""", RegexOption.IGNORE_CASE)

    fun parse(
        transcript: String,
        nowDate: LocalDate = LocalDate.now()
    ): VoiceReminderParseResult {
        val raw = transcript.trim()
        if (raw.isBlank()) {
            return VoiceReminderParseResult(
                title = "",
                scheduledDate = null,
                scheduledTime = null
            )
        }
        val normalized = normalize(raw)
        val scheduledDate = detectDate(normalized, nowDate)
        val scheduledTime = detectTime(normalized)

        val cleanedTitle = buildTitle(raw)
        return VoiceReminderParseResult(
            title = cleanedTitle.ifBlank { raw },
            scheduledDate = scheduledDate,
            scheduledTime = scheduledTime
        )
    }

    private fun detectDate(normalized: String, nowDate: LocalDate): LocalDate? {
        return when {
            normalized.contains("tomorrow") || normalized.contains("manana") || normalized.contains("mañana") -> {
                nowDate.plusDays(1)
            }

            normalized.contains("today") || normalized.contains("hoy") -> nowDate
            else -> {
                val detectedWeekday = weekdayAliases.entries
                    .firstOrNull { (alias, _) ->
                        Regex("""\b$alias\b""", RegexOption.IGNORE_CASE).containsMatchIn(normalized)
                    }
                    ?.value
                detectedWeekday?.let { weekday ->
                    nowDate.with(TemporalAdjusters.nextOrSame(weekday))
                }
            }
        }
    }

    private fun detectTime(normalized: String): LocalTime? {
        val match = timeRegex.find(normalized) ?: return null
        val rawHour = match.groupValues[1].toIntOrNull() ?: return null
        val rawMinute = match.groupValues[2].toIntOrNull() ?: 0
        if (rawMinute !in 0..59) return null

        val suffix = match.groupValues[3].lowercase(Locale.getDefault())
        val hour = when (suffix) {
            "am" -> when (rawHour) {
                12 -> 0
                in 1..11 -> rawHour
                else -> return null
            }

            "pm" -> when (rawHour) {
                12 -> 12
                in 1..11 -> rawHour + 12
                else -> return null
            }

            else -> rawHour
        }
        if (hour !in 0..23) return null
        return LocalTime.of(hour, rawMinute)
    }

    private fun buildTitle(raw: String): String {
        var title = raw
        val phrases = listOf(
            "remind me to",
            "remind me",
            "remember to",
            "recordarme",
            "recuérdame",
            "recuerdame",
            "acuérdame",
            "acuerdame"
        )
        val matchedPrefix = phrases.firstOrNull { normalize(title).startsWith(it) }
        if (matchedPrefix != null) {
            val wordsToDrop = matchedPrefix.split(" ").size
            title = title.trim().split(Regex("""\s+""")).drop(wordsToDrop).joinToString(" ")
        }

        val removableTokens = listOf(
            "tomorrow",
            "today",
            "mañana",
            "manana",
            "hoy",
            "at",
            "a las",
            "a la",
            "el"
        ) + weekdayAliases.keys

        removableTokens.forEach { token ->
            val regex = Regex("""\b$token\b""", RegexOption.IGNORE_CASE)
            title = title.replace(regex, " ")
        }
        title = title.replace(timeRegex, " ")
        title = title.replace(Regex("""\s+"""), " ").trim(' ', ',', '.', ';', ':')
        return title
    }

    private fun normalize(value: String): String {
        return Normalizer.normalize(value.lowercase(Locale.getDefault()), Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
    }
}

data class VoiceReminderParseResult(
    val title: String,
    val scheduledDate: LocalDate?,
    val scheduledTime: LocalTime?
)
