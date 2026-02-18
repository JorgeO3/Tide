package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.entity.CadencePresetEntity
import com.example.tide.data.repository.TideServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

class CadencePresetsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    private val _presets = MutableStateFlow<List<CadencePresetEntity>>(emptyList())
    val presets: StateFlow<List<CadencePresetEntity>> = _presets.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.cadencePresets()
                .flowOn(Dispatchers.Default)
                .collect { _presets.value = it }
        }
    }

    fun setDefaultPreset(id: String) {
        viewModelScope.launch {
            repository.setDefaultCadencePreset(id)
            val name = _presets.value.firstOrNull { it.id == id }?.name ?: "Preset"
            _messages.emit("$name set as default")
        }
    }
}
