package com.example.tide.scheduler.workers

import com.example.tide.data.entity.ReminderPriority
import com.example.tide.settings.FocusProfile
import io.kotest.matchers.shouldBe
import org.junit.Test

class FocusProfileNotificationPolicyTest {

    @Test
    fun `important reminders bypass profile filters`() {
        FocusProfileNotificationPolicy.shouldPost(
            profile = FocusProfile.NIGHT,
            category = "work",
            tags = emptyList(),
            workKeywords = setOf("work", "meeting"),
            mutedTags = emptySet(),
            workAllowedTags = emptySet(),
            personalBlockedTags = emptySet(),
            nightAllowImportantOnly = true,
            priority = ReminderPriority.IMPORTANT
        ) shouldBe true
    }

    @Test
    fun `work profile allows work categories and blocks personal`() {
        FocusProfileNotificationPolicy.shouldPost(
            profile = FocusProfile.WORK,
            category = "meeting",
            tags = listOf("planning"),
            workKeywords = setOf("work", "meeting"),
            mutedTags = emptySet(),
            workAllowedTags = emptySet(),
            personalBlockedTags = emptySet(),
            nightAllowImportantOnly = true,
            priority = ReminderPriority.NORMAL
        ) shouldBe true

        FocusProfileNotificationPolicy.shouldPost(
            profile = FocusProfile.WORK,
            category = "family",
            tags = listOf("home"),
            workKeywords = setOf("work", "meeting"),
            mutedTags = emptySet(),
            workAllowedTags = emptySet(),
            personalBlockedTags = emptySet(),
            nightAllowImportantOnly = true,
            priority = ReminderPriority.NORMAL
        ) shouldBe false
    }

    @Test
    fun `muted tags block normal reminders in any profile`() {
        FocusProfileNotificationPolicy.shouldPost(
            profile = FocusProfile.ALL,
            category = "health",
            tags = listOf("mute_me"),
            workKeywords = setOf("work"),
            mutedTags = setOf("mute_me"),
            workAllowedTags = emptySet(),
            personalBlockedTags = emptySet(),
            nightAllowImportantOnly = true,
            priority = ReminderPriority.NORMAL
        ) shouldBe false
    }

    @Test
    fun `personal profile blocks explicit personal blocked tags`() {
        FocusProfileNotificationPolicy.shouldPost(
            profile = FocusProfile.PERSONAL,
            category = "home",
            tags = listOf("urgent_personal_block"),
            workKeywords = setOf("work"),
            mutedTags = emptySet(),
            workAllowedTags = emptySet(),
            personalBlockedTags = setOf("urgent_personal_block"),
            nightAllowImportantOnly = true,
            priority = ReminderPriority.NORMAL
        ) shouldBe false
    }

    @Test
    fun `work profile allows explicit work allowed tags even without work keywords`() {
        FocusProfileNotificationPolicy.shouldPost(
            profile = FocusProfile.WORK,
            category = "family",
            tags = listOf("client"),
            workKeywords = setOf("work"),
            mutedTags = emptySet(),
            workAllowedTags = setOf("client"),
            personalBlockedTags = emptySet(),
            nightAllowImportantOnly = true,
            priority = ReminderPriority.NORMAL
        ) shouldBe true
    }
}
