package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(FlowPreview::class)
class OneShotViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    private val settingsRepository = TideServiceLocator.settingsRepository(application)

    private val filter = MutableStateFlow(OneShotFilter.UPCOMING)
    private val searchQuery = MutableStateFlow("")
    private val selectedTag = MutableStateFlow<String?>(null)

    private val _uiState = MutableStateFlow(OneShotUiState())
    val uiState: StateFlow<OneShotUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.oneShotRemindersIncludingArchived(),
                filter,
                searchQuery,
                selectedTag,
                settingsRepository.use24HourFormat
            ) { reminders, selectedFilter, query, activeTag, use24h ->
                val now = Instant.now()
                val normalizedQuery = query.trim().lowercase()
                val allTags = reminders
                    .flatMap { TagCodec.deserialize(it.tags) }
                    .distinct()
                    .sortedBy { it.lowercase() }
                val base = reminders.filter { reminder ->
                    when (selectedFilter) {
                        OneShotFilter.UPCOMING -> {
                            !reminder.archived && (reminder.dueAt == null || !reminder.dueAt.isBefore(now))
                        }
                        OneShotFilter.COMPLETED -> reminder.archived
                        OneShotFilter.MISSED -> {
                            !reminder.archived && reminder.dueAt?.isBefore(now) == true
                        }
                    }
                }.filter { reminder ->
                    activeTag == null || TagCodec.deserialize(reminder.tags).contains(activeTag)
                }
                val filtered = if (normalizedQuery.isBlank()) {
                    base
                } else {
                    base.filter { reminder ->
                        reminder.title.lowercase().contains(normalizedQuery) ||
                            reminder.notes.orEmpty().lowercase().contains(normalizedQuery) ||
                            reminder.category.lowercase().contains(normalizedQuery) ||
                            TagCodec.deserialize(reminder.tags).any { it.lowercase().contains(normalizedQuery) }
                    }
                }
                val uiItems = filtered.map { reminder ->
                    OneShotReminderItem(
                        id = reminder.id,
                        title = reminder.title,
                        notes = reminder.notes,
                        dueText = formatDueAt(reminder.dueAt, use24h),
                        tags = TagCodec.deserialize(reminder.tags)
                    )
                }

                OneShotUiState(
                    reminders = StableList(uiItems),
                    selectedFilter = selectedFilter,
                    searchQuery = query,
                    selectedTag = activeTag,
                    availableTags = StableList(allTags),
                    use24HourFormat = use24h
                )
            }.flowOn(Dispatchers.Default)
                .debounce(50)
                .distinctUntilChanged()
                .collect { state ->
                _uiState.value = state
            }
        }
    }

    fun setFilter(value: OneShotFilter) {
        filter.value = value
    }

    fun updateSearchQuery(value: String) {
        searchQuery.value = value
    }

    fun setTagFilter(value: String?) {
        selectedTag.value = value
    }

    fun deleteReminder(reminderId: String, title: String) {
        viewModelScope.launch {
            repository.deleteReminder(reminderId)
            _messages.emit("$title deleted")
        }
    }
}

data class OneShotUiState(
    val reminders: StableList<OneShotReminderItem> = StableList(),
    val selectedFilter: OneShotFilter = OneShotFilter.UPCOMING,
    val searchQuery: String = "",
    val selectedTag: String? = null,
    val availableTags: StableList<String> = StableList(),
    val use24HourFormat: Boolean = false
)

data class OneShotReminderItem(
    val id: String,
    val title: String,
    val notes: String?,
    val dueText: String,
    val tags: List<String> = emptyList()
)

enum class OneShotFilter {
    UPCOMING,
    COMPLETED,
    MISSED
}

private fun formatDueAt(dueAt: Instant?, use24h: Boolean): String {
    val value = dueAt ?: return "not set"
    val pattern = if (use24h) "yyyy-MM-dd HH:mm" else "yyyy-MM-dd h:mm a"
    return value.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}
