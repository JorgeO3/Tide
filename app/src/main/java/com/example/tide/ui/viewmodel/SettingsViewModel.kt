package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.repository.TideServiceLocator
import com.example.tide.domain.cadence.CadenceOffsetCodec
import com.example.tide.settings.QuietHoursMode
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
import java.time.LocalTime

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepository = TideServiceLocator.settingsRepository(application)

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            val quietHoursFlow = combine(
                settingsRepository.quietHoursStart,
                settingsRepository.quietHoursEnd
            ) { start, end ->
                start to end
            }
            val defaultCadencesFlow = combine(
                settingsRepository.defaultOneShotCadence,
                settingsRepository.defaultMonthlyCadence,
                settingsRepository.defaultYearlyCadence
            ) { oneShot, monthly, yearly ->
                Triple(oneShot, monthly, yearly)
            }
            val customCadencesFlow = combine(
                settingsRepository.customOneShotCadenceOffsets,
                settingsRepository.customMonthlyCadenceOffsets,
                settingsRepository.customYearlyCadenceOffsets
            ) { oneShot, monthly, yearly ->
                Triple(oneShot, monthly, yearly)
            }
            val coreFlow = combine(
                quietHoursFlow,
                settingsRepository.defaultTimeOfDay,
                settingsRepository.quietHoursMode,
                defaultCadencesFlow,
                customCadencesFlow
            ) { quietHours, defaultTime, quietHoursMode, defaultCadences, customCadences ->
                CoreSettingsState(
                    quietHoursStart = quietHours.first,
                    quietHoursEnd = quietHours.second,
                    defaultTime = defaultTime,
                    quietHoursMode = quietHoursMode,
                    defaultOneShotCadence = defaultCadences.first,
                    defaultMonthlyCadence = defaultCadences.second,
                    defaultYearlyCadence = defaultCadences.third,
                    customOneShotCadenceOffsets = customCadences.first,
                    customMonthlyCadenceOffsets = customCadences.second,
                    customYearlyCadenceOffsets = customCadences.third
                )
            }

            combine(
                coreFlow,
                settingsRepository.rollingWindowDays,
                settingsRepository.debugMode,
                settingsRepository.use24HourFormat
            ) { core: CoreSettingsState, 
                rollingWindowDays: Int, 
                debugMode: Boolean, 
                use24h: Boolean ->
                
                SettingsUiState(
                    quietHoursStart = core.quietHoursStart,
                    quietHoursEnd = core.quietHoursEnd,
                    quietHoursMode = core.quietHoursMode,
                    defaultTime = core.defaultTime,
                    defaultOneShotCadence = core.defaultOneShotCadence,
                    defaultMonthlyCadence = core.defaultMonthlyCadence,
                    defaultYearlyCadence = core.defaultYearlyCadence,
                    customOneShotCadenceOffsets = core.customOneShotCadenceOffsets,
                    customMonthlyCadenceOffsets = core.customMonthlyCadenceOffsets,
                    customYearlyCadenceOffsets = core.customYearlyCadenceOffsets,
                    rollingWindowDays = rollingWindowDays,
                    debugMode = debugMode,
                    use24HourFormat = use24h
                )
            }.distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .collect { state ->
                _uiState.value = state
            }
        }
    }

    fun updateTimeFormat(use24h: Boolean) {
        viewModelScope.launch {
            settingsRepository.setTimeFormat(use24h)
        }
    }

    fun updateDebugMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDebugMode(enabled)
        }
    }

    fun updateQuietHoursStart(value: LocalTime) {
        viewModelScope.launch {
            val state = _uiState.value
            settingsRepository.setQuietHours(value, state.quietHoursEnd)
        }
    }

    fun updateQuietHoursEnd(value: LocalTime) {
        viewModelScope.launch {
            val state = _uiState.value
            settingsRepository.setQuietHours(state.quietHoursStart, value)
        }
    }

    fun updateDefaultTime(value: LocalTime) {
        viewModelScope.launch {
            settingsRepository.setDefaultTimeOfDay(value)
        }
    }

    fun updateQuietHoursMode(value: QuietHoursMode) {
        viewModelScope.launch {
            settingsRepository.setQuietHoursMode(value)
        }
    }

    fun updateRollingWindowDays(value: String) {
        val parsed = value.trim().toIntOrNull()
        if (parsed == null || parsed !in 7..365) {
            viewModelScope.launch {
                _messages.emit("Rolling window must be between 7 and 365 days.")
            }
            return
        }
        viewModelScope.launch {
            settingsRepository.setRollingWindowDays(parsed)
            _messages.emit("Rolling window updated to $parsed days.")
        }
    }

    fun updateOneShotCadence(value: String) {
        updateCadences(
            oneShot = value,
            monthly = _uiState.value.defaultMonthlyCadence,
            yearly = _uiState.value.defaultYearlyCadence
        )
    }

    fun updateMonthlyCadence(value: String) {
        updateCadences(
            oneShot = _uiState.value.defaultOneShotCadence,
            monthly = value,
            yearly = _uiState.value.defaultYearlyCadence
        )
    }

    fun updateYearlyCadence(value: String) {
        updateCadences(
            oneShot = _uiState.value.defaultOneShotCadence,
            monthly = _uiState.value.defaultMonthlyCadence,
            yearly = value
        )
    }

    private fun updateCadences(oneShot: String, monthly: String, yearly: String) {
        viewModelScope.launch {
            settingsRepository.setDefaultCadences(oneShot, monthly, yearly)
        }
    }

    fun updateCustomOneShotOffsets(value: String) {
        updateCustomOffsets(
            oneShot = value,
            monthly = _uiState.value.customMonthlyCadenceOffsets,
            yearly = _uiState.value.customYearlyCadenceOffsets
        )
    }

    fun updateCustomMonthlyOffsets(value: String) {
        updateCustomOffsets(
            oneShot = _uiState.value.customOneShotCadenceOffsets,
            monthly = value,
            yearly = _uiState.value.customYearlyCadenceOffsets
        )
    }

    fun updateCustomYearlyOffsets(value: String) {
        updateCustomOffsets(
            oneShot = _uiState.value.customOneShotCadenceOffsets,
            monthly = _uiState.value.customMonthlyCadenceOffsets,
            yearly = value
        )
    }

    private fun updateCustomOffsets(oneShot: String, monthly: String, yearly: String) {
        if (CadenceOffsetCodec.parse(oneShot) == null ||
            CadenceOffsetCodec.parse(monthly) == null ||
            CadenceOffsetCodec.parse(yearly) == null
        ) {
            viewModelScope.launch {
                _messages.emit("Custom offsets invalid. Use format like -30d,-7d,-1d,0h")
            }
            return
        }
        viewModelScope.launch {
            settingsRepository.setCustomCadenceOffsets(oneShot, monthly, yearly)
            _messages.emit("Custom cadence offsets updated.")
        }
    }
}

private data class CoreSettingsState(
    val quietHoursStart: LocalTime,
    val quietHoursEnd: LocalTime,
    val quietHoursMode: QuietHoursMode,
    val defaultTime: LocalTime,
    val defaultOneShotCadence: String,
    val defaultMonthlyCadence: String,
    val defaultYearlyCadence: String,
    val customOneShotCadenceOffsets: String,
    val customMonthlyCadenceOffsets: String,
    val customYearlyCadenceOffsets: String
)

data class SettingsUiState(
    val quietHoursStart: LocalTime = LocalTime.of(22, 0),
    val quietHoursEnd: LocalTime = LocalTime.of(8, 0),
    val quietHoursMode: QuietHoursMode = QuietHoursMode.SILENT,
    val defaultTime: LocalTime = LocalTime.of(9, 0),
    val defaultOneShotCadence: String = "normal",
    val defaultMonthlyCadence: String = "normal",
    val defaultYearlyCadence: String = "strict",
    val customOneShotCadenceOffsets: String = CadenceOffsetCodec.DEFAULT_ONE_SHOT,
    val customMonthlyCadenceOffsets: String = CadenceOffsetCodec.DEFAULT_MONTHLY,
    val customYearlyCadenceOffsets: String = CadenceOffsetCodec.DEFAULT_YEARLY,
    val rollingWindowDays: Int = 90,
    val debugMode: Boolean = false,
    val use24HourFormat: Boolean = false
)
