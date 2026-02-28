package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.entity.ChecklistItemEntity
import com.example.tide.data.entity.ReminderAttachmentEntity
import com.example.tide.data.entity.ReminderEntity
import com.example.tide.data.entity.ScheduleEntity
import com.example.tide.data.entity.ScheduledInstanceEntity
import com.example.tide.data.repository.TideServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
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
    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()
    private var boundReminderId: String? = null

    fun bind(reminderId: String) {
        if (boundReminderId == reminderId) return
        boundReminderId = reminderId
        viewModelScope.launch {
            val detailFlow = combine(
                repository.reminder(reminderId),
                repository.schedule(reminderId),
                repository.scheduledInstancesByReminder(reminderId),
                repository.checklistItems(reminderId),
                repository.reminderAttachments(reminderId)
            ) { reminder, schedule, instances, checklist, attachments ->
                ReminderDetailUiState(
                    reminder = reminder,
                    schedule = schedule,
                    instances = instances.sortedBy { it.scheduledAt },
                    checklistItems = checklist.sortedBy { it.position },
                    attachments = attachments.sortedBy { it.position }
                )
            }
            combine(detailFlow, settingsRepository.use24HourFormat) { detail, use24h ->
                detail.copy(use24HourFormat = use24h)
            }.flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { _uiState.value = it }
        }
    }

    fun toggleChecklistItem(itemId: String, checked: Boolean) {
        viewModelScope.launch {
            repository.toggleChecklistItem(itemId, checked)
        }
    }

    fun addChecklistItem(value: String) {
        val reminderId = boundReminderId ?: return
        viewModelScope.launch {
            repository.addChecklistItem(reminderId, value)
        }
    }

    fun deleteChecklistItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteChecklistItem(itemId)
        }
    }

    fun deleteAttachment(attachmentId: String) {
        viewModelScope.launch {
            repository.deleteAttachment(attachmentId)
        }
    }

    fun deleteReminder(onDeleted: () -> Unit) {
        val reminderId = boundReminderId ?: return
        viewModelScope.launch {
            repository.deleteReminder(reminderId)
            _messages.emit("Reminder deleted")
            onDeleted()
        }
    }
}

data class ReminderDetailUiState(
    val reminder: ReminderEntity? = null,
    val schedule: ScheduleEntity? = null,
    val instances: List<ScheduledInstanceEntity> = emptyList(),
    val checklistItems: List<ChecklistItemEntity> = emptyList(),
    val attachments: List<ReminderAttachmentEntity> = emptyList(),
    val use24HourFormat: Boolean = false
)
