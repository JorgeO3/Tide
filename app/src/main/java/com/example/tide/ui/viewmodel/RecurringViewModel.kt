package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.entity.InstanceKind
import com.example.tide.data.entity.ScheduleEntity
import com.example.tide.data.repository.TideServiceLocator
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class RecurringViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    private val _uiState = MutableStateFlow(RecurringUiState())
    val uiState: StateFlow<RecurringUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.recurringReminders(),
                repository.allSchedules(),
                repository.upcomingScheduled(400)
            ) { reminders, schedules, upcoming ->
                val scheduleMap = schedules.associateBy { it.reminderId }
                val nextDueMap = upcoming
                    .filter { it.kind == InstanceKind.DUE }
                    .groupBy { it.reminderId }
                    .mapValues { (_, instances) -> instances.minByOrNull { it.scheduledAt } }

                val sections = reminders
                    .groupBy { it.category.ifBlank { "Other" } }
                    .toSortedMap(compareBy { it })
                    .map { entry ->
                        val items = entry.value
                            .map { reminder ->
                                val schedule = scheduleMap[reminder.id]
                                val nextDue = nextDueMap[reminder.id]?.scheduledAt
                                RecurringReminderItem(
                                    id = reminder.id,
                                    title = reminder.title,
                                    notes = reminder.notes,
                                    nextOccurrenceText = formatNextOccurrence(nextDue),
                                    cadenceBadge = formatCadenceBadge(schedule),
                                    nextOccurrenceAt = nextDue
                                )
                            }
                            .sortedBy { it.nextOccurrenceAt ?: Instant.MAX }
                        RecurringSection(category = entry.key, reminders = items)
                    }

                RecurringUiState(sections = sections)
            }.flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { _uiState.value = it }
        }
    }

    fun deleteReminder(reminderId: String, title: String) {
        viewModelScope.launch {
            repository.deleteReminder(reminderId)
            _messages.emit("$title deleted")
        }
    }
}

data class RecurringUiState(
    val sections: List<RecurringSection> = emptyList()
)

data class RecurringSection(
    val category: String,
    val reminders: List<RecurringReminderItem>
)

data class RecurringReminderItem(
    val id: String,
    val title: String,
    val notes: String?,
    val nextOccurrenceText: String,
    val cadenceBadge: String,
    val nextOccurrenceAt: Instant?
)

private fun formatCadenceBadge(schedule: ScheduleEntity?): String {
    val rule = schedule?.recurrenceRule ?: return "No cadence"
    rule.advancedType?.let { advanced ->
        return when (advanced) {
            com.example.tide.data.entity.AdvancedRecurrenceType.WEEKDAYS_ONLY -> "Weekdays only"
            com.example.tide.data.entity.AdvancedRecurrenceType.LAST_DAY_OF_MONTH -> "Last day of month"
            com.example.tide.data.entity.AdvancedRecurrenceType.LAST_BUSINESS_DAY -> "Last business day"
            com.example.tide.data.entity.AdvancedRecurrenceType.NTH_WEEKDAY_OF_MONTH -> {
                "${rule.nthWeek ?: 1} ${rule.nthWeekday?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "weekday"}"
            }
        }
    }
    val unit = when (rule.unit) {
        com.example.tide.data.entity.RecurrenceUnit.DAILY -> "day"
        com.example.tide.data.entity.RecurrenceUnit.WEEKLY -> "week"
        com.example.tide.data.entity.RecurrenceUnit.MONTHLY -> "month"
        com.example.tide.data.entity.RecurrenceUnit.YEARLY -> "year"
    }
    val plural = if (rule.interval == 1) "" else "s"
    return "Every ${rule.interval} $unit$plural"
}

private fun formatRelativeTime(scheduledAt: Instant): String {
    val now = Instant.now()
    val minutes = Duration.between(now, scheduledAt).toMinutes()
    return when {
        minutes <= 0 -> "Due now"
        minutes < 60 -> "In ${minutes}m"
        minutes < 24 * 60 -> "In ${minutes / 60}h"
        else -> "In ${minutes / (24 * 60)}d"
    }
}

private fun formatNextOccurrence(scheduledAt: Instant?): String {
    if (scheduledAt == null) return "Next: not scheduled"
    return buildString {
        append("Next: ")
        append(formatRelativeTime(scheduledAt))
        append(" | ")
        append(
            scheduledAt
                .atZone(RECURRING_ZONE)
                .format(RECURRING_DATE_FORMATTER)
        )
    }
}

private val RECURRING_ZONE: ZoneId = ZoneId.systemDefault()
private val RECURRING_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d HH:mm")
