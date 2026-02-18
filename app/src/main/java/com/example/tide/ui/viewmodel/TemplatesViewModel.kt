package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.entity.TemplateEntity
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

class TemplatesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    private val _uiState = MutableStateFlow(TemplatesUiState())
    val uiState: StateFlow<TemplatesUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.builtInTemplates(),
                repository.customTemplates()
            ) { builtIn, custom ->
                TemplatesUiState(
                    builtInTemplates = builtIn,
                    customTemplates = custom
                )
            }.flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { _uiState.value = it }
        }
    }

    fun applyTemplate(template: TemplateEntity) {
        viewModelScope.launch {
            runCatching {
                repository.applyTemplate(template)
            }.onSuccess {
                _messages.emit("Created from ${template.name}")
            }.onFailure {
                _messages.emit("Template failed: ${it.message ?: "Unknown error"}")
            }
        }
    }

    fun deleteTemplate(template: TemplateEntity) {
        viewModelScope.launch {
            repository.deleteTemplate(template.id)
            _messages.emit("Blueprint '${template.name}' removed")
        }
    }
}

data class TemplatesUiState(
    val builtInTemplates: List<TemplateEntity> = emptyList(),
    val customTemplates: List<TemplateEntity> = emptyList()
)