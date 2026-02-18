package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.settings.export.ConflictPolicy
import com.example.tide.settings.export.ExportManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ExportImportViewModel(application: Application) : AndroidViewModel(application) {
    private val exportManager = ExportManager(application)
    private val _uiState = MutableStateFlow(ExportImportUiState())
    val uiState: StateFlow<ExportImportUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun setIncludeSettings(include: Boolean) {
        _uiState.value = _uiState.value.copy(includeSettings = include)
    }

    fun setUseEncryption(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(useEncryption = enabled)
    }

    fun exportTo(uri: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.value = state.copy(isBusy = true)
            val result = exportManager.exportToJson(
                uri = uri,
                includeSettings = state.includeSettings,
                useEncryption = state.useEncryption
            )
            _uiState.value = _uiState.value.copy(isBusy = false)
            _messages.emit(result.getOrElse { "Export failed: ${it.message}" })
        }
    }

    fun importFrom(uri: String, policy: ConflictPolicy) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.value = state.copy(isBusy = true)
            val result = exportManager.importFromJson(uri, policy)
            _uiState.value = _uiState.value.copy(isBusy = false)
            _messages.emit(result.getOrElse { "Import failed: ${it.message}" })
        }
    }
}

data class ExportImportUiState(
    val includeSettings: Boolean = true,
    val useEncryption: Boolean = false,
    val isBusy: Boolean = false
)
