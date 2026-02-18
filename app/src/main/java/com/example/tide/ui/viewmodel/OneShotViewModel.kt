package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class OneShotViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)

    private val filter = MutableStateFlow(OneShotFilter.UPCOMING)
    private val searchQuery = MutableStateFlow("")

    private val _uiState = MutableStateFlow(OneShotUiState())
    val uiState: StateFlow<OneShotUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.oneShotRemindersIncludingArchived(),
                filter,
                searchQuery
            ) { reminders, selectedFilter, query ->
                val now = Instant.now()
                val normalizedQuery = query.trim().lowercase()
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
                }
                val filtered = if (normalizedQuery.isBlank()) {
                    base
                } else {
                    base.filter { reminder ->
                        reminder.title.lowercase().contains(normalizedQuery) ||
                            reminder.notes.orEmpty().lowercase().contains(normalizedQuery) ||
                            reminder.category.lowercase().contains(normalizedQuery)
                    }
                }
                val uiItems = filtered.map { reminder ->
                    OneShotReminderItem(
                        id = reminder.id,
                        title = reminder.title,
                        notes = reminder.notes,
                        dueText = formatDueAt(reminder.dueAt)
                    )
                }

                OneShotUiState(
                    reminders = uiItems,
                    selectedFilter = selectedFilter,
                    searchQuery = query
                )
            }.flowOn(Dispatchers.Default)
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

    fun deleteReminder(reminderId: String, title: String) {
        viewModelScope.launch {
            repository.deleteReminder(reminderId)
            _messages.emit("$title deleted")
        }
    }
}

data class OneShotUiState(
    val reminders: List<OneShotReminderItem> = emptyList(),
    val selectedFilter: OneShotFilter = OneShotFilter.UPCOMING,
    val searchQuery: String = ""
)

data class OneShotReminderItem(
    val id: String,
    val title: String,
    val notes: String?,
    val dueText: String
)

enum class OneShotFilter {
    UPCOMING,
    COMPLETED,
    MISSED
}

private fun formatDueAt(dueAt: Instant?): String {
    val value = dueAt ?: return "not set"
    return value.atZone(ONE_SHOT_ZONE).format(ONE_SHOT_DUE_FORMATTER)
}

private val ONE_SHOT_ZONE: ZoneId = ZoneId.systemDefault()
private val ONE_SHOT_DUE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
