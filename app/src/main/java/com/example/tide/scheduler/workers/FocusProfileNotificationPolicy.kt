package com.example.tide.scheduler.workers

import com.example.tide.data.entity.ReminderPriority
import com.example.tide.settings.FocusProfile
import java.util.Locale

internal object FocusProfileNotificationPolicy {
    fun shouldPost(
        profile: FocusProfile,
        category: String,
        tags: List<String>,
        workKeywords: Set<String>,
        mutedTags: Set<String>,
        workAllowedTags: Set<String>,
        personalBlockedTags: Set<String>,
        nightAllowImportantOnly: Boolean,
        priority: ReminderPriority
    ): Boolean {
        if (priority == ReminderPriority.IMPORTANT && nightAllowImportantOnly) {
            return true
        }

        val normalizedCategory = category.trim().lowercase(Locale.ROOT)
        val normalizedTags = tags.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotBlank() }
        if (normalizedTags.any { it in mutedTags }) {
            return false
        }

        val matchesWorkKeyword = normalizedCategory in workKeywords || normalizedTags.any { it in workKeywords }
        val matchesExplicitWorkTag = normalizedTags.any { it in workAllowedTags }
        val matchesWork = matchesWorkKeyword || matchesExplicitWorkTag
        return when (profile) {
            FocusProfile.ALL -> true
            FocusProfile.WORK -> matchesWork
            FocusProfile.PERSONAL -> !matchesWork && normalizedTags.none { it in personalBlockedTags }
            FocusProfile.NIGHT -> !nightAllowImportantOnly
        }
    }
}
