package com.example.tide.util

import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class VoiceReminderParserTest {

    @Test
    fun `parses english tomorrow with pm time`() {
        val base = LocalDate.of(2026, 2, 19)
        val parsed = VoiceReminderParser.parse(
            transcript = "Remind me to call doctor tomorrow at 3:30 pm",
            nowDate = base
        )

        parsed.title shouldBe "call doctor"
        parsed.scheduledDate shouldBe LocalDate.of(2026, 2, 20)
        parsed.scheduledTime shouldBe LocalTime.of(15, 30)
    }

    @Test
    fun `parses spanish weekday and 24h time`() {
        val base = LocalDate.of(2026, 2, 19) // Thursday
        val parsed = VoiceReminderParser.parse(
            transcript = "Recuérdame enviar reporte el viernes a las 16:10",
            nowDate = base
        )

        parsed.title shouldBe "enviar reporte"
        parsed.scheduledDate shouldBe LocalDate.of(2026, 2, 20)
        parsed.scheduledTime shouldBe LocalTime.of(16, 10)
    }
}
