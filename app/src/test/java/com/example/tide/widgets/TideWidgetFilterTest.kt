package com.example.tide.widgets

import com.example.tide.data.dao.UpcomingScheduledReminderRow
import com.example.tide.data.entity.ReminderPriority
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class TideWidgetFilterTest {

    private val sample = listOf(
        UpcomingScheduledReminderRow(
            instanceId = "1",
            reminderId = "r1",
            scheduledAt = Instant.parse("2026-02-19T10:00:00Z"),
            reminderTitle = "Standup",
            reminderCategory = "Work",
            reminderPriority = ReminderPriority.IMPORTANT
        ),
        UpcomingScheduledReminderRow(
            instanceId = "2",
            reminderId = "r2",
            scheduledAt = Instant.parse("2026-02-19T11:00:00Z"),
            reminderTitle = "Grocery",
            reminderCategory = "Personal",
            reminderPriority = ReminderPriority.NORMAL
        ),
        UpcomingScheduledReminderRow(
            instanceId = "3",
            reminderId = "r3",
            scheduledAt = Instant.parse("2026-02-19T12:00:00Z"),
            reminderTitle = "Budget",
            reminderCategory = "Work Finance",
            reminderPriority = ReminderPriority.NORMAL
        )
    )

    @Test
    fun `applies category filter with case-insensitive contains`() {
        val filtered = applyWidgetFilters(
            upcoming = sample,
            config = TideWidgetConfig(
                maxItems = 5,
                showDoneAction = true,
                showSnoozeAction = true,
                categoryFilter = "work"
            )
        )

        assertEquals(listOf("r1", "r3"), filtered.map { it.reminderId })
    }

    @Test
    fun `applies important-only filter`() {
        val filtered = applyWidgetFilters(
            upcoming = sample,
            config = TideWidgetConfig(
                maxItems = 5,
                showDoneAction = true,
                showSnoozeAction = true,
                importantOnly = true
            )
        )

        assertEquals(listOf("r1"), filtered.map { it.reminderId })
    }

    @Test
    fun `keeps all items when no advanced filters are set`() {
        val filtered = applyWidgetFilters(
            upcoming = sample,
            config = TideWidgetConfig(
                maxItems = 5,
                showDoneAction = true,
                showSnoozeAction = true
            )
        )

        assertEquals(sample.map { it.reminderId }, filtered.map { it.reminderId })
    }
}
