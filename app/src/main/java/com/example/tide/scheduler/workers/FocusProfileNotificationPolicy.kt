package com.example.tide.scheduler.workers

import com.example.tide.data.entity.ReminderPriority
import com.example.tide.settings.FocusProfile
import java.util.Locale

internal object FocusProfileNotificationPolicy {
    private val workKeywords = setOf("work", "office", "career", "project", "meeting")

    fun shouldPost(
        profile: FocusProfile,
        category: String,
        priority: ReminderPriority
    ): Boolean {
        if (priority == ReminderPriority.IMPORTANT) {
            return true
        }

        val normalized = category.trim().lowercase(Locale.ROOT)
        return when (profile) {
            FocusProfile.ALL -> true
            FocusProfile.WORK -> normalized in workKeywords
            FocusProfile.PERSONAL -> normalized !in workKeywords
            FocusProfile.NIGHT -> false
        }
    }
}
