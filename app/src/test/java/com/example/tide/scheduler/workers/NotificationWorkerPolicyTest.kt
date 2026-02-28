package com.example.tide.scheduler.workers

import com.example.tide.data.entity.ReminderPriority
import io.kotest.matchers.shouldBe
import org.junit.Test

class NotificationWorkerPolicyTest {

    @Test
    fun `normal priority does not escalate`() {
        NotificationWorkerPolicy.escalationLevel(
            priority = ReminderPriority.NORMAL,
            postedCountToday = 5
        ) shouldBe 0
    }

    @Test
    fun `important priority escalates with posted count`() {
        NotificationWorkerPolicy.escalationLevel(
            priority = ReminderPriority.IMPORTANT,
            postedCountToday = 2
        ) shouldBe 2
    }
}
