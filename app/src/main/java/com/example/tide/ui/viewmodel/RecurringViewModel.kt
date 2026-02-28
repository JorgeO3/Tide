package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.entity.InstanceKind
import com.example.tide.data.entity.ScheduleEntity
import com.example.tide.data.repository.TideServiceLocator
import com.example.tide.ui.utils.StableList
import com.example.tide.util.TagCodec
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(FlowPreview::class)
class RecurringViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    private val settingsRepository = TideServiceLocator.settingsRepository(application)
    private val _uiState = MutableStateFlow(RecurringUiState())
    val uiState: StateFlow<RecurringUiState> = _uiState.asStateFlow()
    private val selectedTag = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var activated = false

    /** Called the first time the Routines tab is selected. Starts the DB flow lazily. */
    fun activate() {
        if (activated) return
        activated = true
        viewModelScope.launch {
            val filtersFlow = combine(selectedTag, searchQuery) { tag, query ->
                tag to query
            }
            combine(
                repository.recurringReminders(),
                repository.allSchedules(),
                repository.upcomingScheduled(50),
                filtersFlow,
                settingsRepository.use24HourFormat
            ) { reminders, schedules, upcoming, filters, use24h ->
                val activeTag = filters.first
                val query = filters.second
                val scheduleMap = schedules.associateBy { it.reminderId }
                val nextDueMap = upcoming
                    .filter { it.kind == InstanceKind.DUE }
                    .groupBy { it.reminderId }
                    .mapValues { (_, instances) -> instances.minByOrNull { it.scheduledAt } }
                val normalizedQuery = query.trim().lowercase()
                val allTags = reminders
                    .flatMap { TagCodec.deserialize(it.tags) }
                    .distinct()
                    .sortedBy { it.lowercase() }

                val sections = reminders
                    .filter { reminder ->
                        activeTag == null || TagCodec.deserialize(reminder.tags).contains(activeTag)
                    }
                    .filter { reminder ->
                        if (normalizedQuery.isBlank()) {
                            true
                        } else {
                            reminder.title.lowercase().contains(normalizedQuery) ||
                                reminder.notes.orEmpty().lowercase().contains(normalizedQuery) ||
                                reminder.category.lowercase().contains(normalizedQuery) ||
                                TagCodec.deserialize(reminder.tags).any { it.lowercase().contains(normalizedQuery) }
                        }
                    }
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
                                    nextOccurrenceText = formatNextOccurrence(nextDue, use24h),
                                    cadenceBadge = formatCadenceBadge(schedule),
                                    nextOccurrenceAt = nextDue,
                                    tags = TagCodec.deserialize(reminder.tags)
                                )
                            }
                            .sortedBy { it.nextOccurrenceAt ?: Instant.MAX }
                        RecurringSection(category = entry.key, reminders = StableList(items))
                    }

                RecurringUiState(
                    sections = StableList(sections),
                    selectedTag = activeTag,
                    availableTags = StableList(allTags),
                    searchQuery = query,
                    use24HourFormat = use24h
                )
            }.flowOn(Dispatchers.Default)
                .debounce(50)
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

    fun setTagFilter(value: String?) {
        selectedTag.value = value
    }

    fun updateSearchQuery(value: String) {
        searchQuery.value = value
    }
}

data class RecurringUiState(
    val sections: StableList<RecurringSection> = StableList(),
    val selectedTag: String? = null,
    val availableTags: StableList<String> = StableList(),
    val searchQuery: String = "",
    val use24HourFormat: Boolean = false
)

data class RecurringSection(
    val category: String,
    val reminders: StableList<RecurringReminderItem>
)

data class RecurringReminderItem(
    val id: String,
    val title: String,
    val notes: String?,
    val nextOccurrenceText: String,
    val cadenceBadge: String,
    val nextOccurrenceAt: Instant?,
    val tags: List<String> = emptyList()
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

// Factory for formatters — ensures they use the current Locale.getDefault()
private fun getRecurringFormatter(use24h: Boolean): DateTimeFormatter {
    val pattern = if (use24h) "EEE, MMM d HH:mm" else "EEE, MMM d h:mm a"
    return DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
}

private fun formatNextOccurrence(scheduledAt: Instant?, use24h: Boolean): String {
    if (scheduledAt == null) return "Next: not scheduled"
    val formatter = getRecurringFormatter(use24h)
    return buildString {
        append("Next: ")
        append(formatRelativeTime(scheduledAt))
        append(" | ")
        append(scheduledAt.atZone(ZoneId.systemDefault()).format(formatter))
    }
}
