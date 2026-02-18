package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.TemplateEntity
import com.example.tide.data.repository.TideServiceLocator
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

class TemplateFormViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    
    private val _uiState = MutableStateFlow(TemplateFormUiState())
    val uiState: StateFlow<TemplateFormUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<TemplateFormEvent>()
    val events: SharedFlow<TemplateFormEvent> = _events.asSharedFlow()

    private var loadedTemplateId: String? = null

    fun initialize(templateId: String?) {
        if (templateId == null || loadedTemplateId == templateId) return
        loadedTemplateId = templateId
        
        viewModelScope.launch {
            // We need a getTemplateSync or similar in repository
            // Since it's a Flow in the current repo, let's collect the first
            val template = repository.customTemplates().first().firstOrNull { it.id == templateId }
                ?: repository.builtInTemplates().first().firstOrNull { it.id == templateId }
            
            template?.let { t ->
                _uiState.update { it.copy(
                    templateId = t.id,
                    name = t.name,
                    title = t.title,
                    notes = t.notes ?: "",
                    category = t.category,
                    type = t.type,
                    isEditMode = true
                ) }
            }
        }
    }

    fun updateName(value: String) { _uiState.update { it.copy(name = value) } }
    fun updateTitle(value: String) { _uiState.update { it.copy(title = value) } }
    fun updateNotes(value: String) { _uiState.update { it.copy(notes = value) } }
    fun updateCategory(value: String) { _uiState.update { it.copy(category = value) } }
    fun updateType(value: ReminderType) { _uiState.update { it.copy(type = value) } }

    fun save() {
        val state = _uiState.value
        if (state.name.isBlank() || state.title.isBlank()) {
            viewModelScope.launch { _events.emit(TemplateFormEvent.Message("Name and Title are required")) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val template = TemplateEntity(
                id = state.templateId ?: UUID.randomUUID().toString(),
                name = state.name.trim(),
                title = state.title.trim(),
                notes = state.notes.trim().ifBlank { null },
                type = state.type,
                category = state.category.trim().ifBlank { "General" },
                recurrenceRule = null, 
                cadencePresetId = "normal",
                isBuiltIn = false
            )
            repository.saveTemplate(template)
            _events.emit(TemplateFormEvent.Saved)
        }
    }
}

data class TemplateFormUiState(
    val templateId: String? = null,
    val name: String = "",
    val title: String = "",
    val notes: String = "",
    val category: String = "General",
    val type: ReminderType = ReminderType.ONE_SHOT,
    val isSaving: Boolean = false,
    val isEditMode: Boolean = false
)

sealed class TemplateFormEvent {
    data class Message(val value: String) : TemplateFormEvent()
    data object Saved : TemplateFormEvent()
}
