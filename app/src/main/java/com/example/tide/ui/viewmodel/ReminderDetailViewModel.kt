package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.entity.ReminderEntity
import com.example.tide.data.entity.ScheduleEntity
import com.example.tide.data.entity.ScheduledInstanceEntity
import com.example.tide.data.repository.TideServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

class ReminderDetailViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    private val settingsRepository = TideServiceLocator.settingsRepository(application)
    private val _uiState = MutableStateFlow(ReminderDetailUiState())
    val uiState: StateFlow<ReminderDetailUiState> = _uiState.asStateFlow()
    private var boundReminderId: String? = null

    fun bind(reminderId: String) {
        if (boundReminderId == reminderId) return
        boundReminderId = reminderId
        viewModelScope.launch {
            combine(
                repository.reminder(reminderId),
                repository.schedule(reminderId),
                repository.scheduledInstancesByReminder(reminderId),
                settingsRepository.use24HourFormat
            ) { reminder, schedule, instances, use24h ->
                ReminderDetailUiState(
                    reminder = reminder,
                    schedule = schedule,
                    instances = instances.sortedBy { it.scheduledAt },
                    use24HourFormat = use24h
                )
            }.flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { _uiState.value = it }
        }
    }
}

data class ReminderDetailUiState(
    val reminder: ReminderEntity? = null,
    val schedule: ScheduleEntity? = null,
    val instances: List<ScheduledInstanceEntity> = emptyList(),
    val use24HourFormat: Boolean = false
)