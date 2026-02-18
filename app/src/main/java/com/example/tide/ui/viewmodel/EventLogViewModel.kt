package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.entity.EventLogEntity
import com.example.tide.data.repository.TideServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

class EventLogViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    private val _events = MutableStateFlow<List<EventLogEntity>>(emptyList())
    val events: StateFlow<List<EventLogEntity>> = _events.asStateFlow()

    init {
        viewModelScope.launch {
            repository.recentEvents(200)
                .flowOn(Dispatchers.Default)
                .collect { _events.value = it }
        }
    }
}
