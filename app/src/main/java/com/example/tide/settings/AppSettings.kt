package com.example.tide.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.tide.domain.cadence.CadenceOffsetCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalTime

class AppSettings(private val dataStore: DataStore<Preferences>) {
    // Quiet Hours
    val quietHoursStart: Flow<LocalTime> = dataStore.data
        .map { preferences ->
            val hours = preferences[QUIET_HOURS_START_HOUR] ?: 22
            val minutes = preferences[QUIET_HOURS_START_MINUTE] ?: 0
            LocalTime.of(hours, minutes)
        }
    
    val quietHoursEnd: Flow<LocalTime> = dataStore.data
        .map { preferences ->
            val hours = preferences[QUIET_HOURS_END_HOUR] ?: 8
            val minutes = preferences[QUIET_HOURS_END_MINUTE] ?: 0
            LocalTime.of(hours, minutes)
        }

    val quietHoursMode: Flow<QuietHoursMode> = dataStore.data
        .map { preferences ->
            preferences[QUIET_HOURS_MODE]
                ?.let { runCatching { QuietHoursMode.valueOf(it) }.getOrNull() }
                ?: QuietHoursMode.SILENT
        }
    
    // Default Times
    val defaultTimeOfDay: Flow<LocalTime> = dataStore.data
        .map { preferences ->
            val hours = preferences[DEFAULT_TIME_HOUR] ?: 9
            val minutes = preferences[DEFAULT_TIME_MINUTE] ?: 0
            LocalTime.of(hours, minutes)
        }
    
    // Cadence Presets
    val defaultOneShotCadence: Flow<String> = dataStore.data
        .map { preferences -> preferences[DEFAULT_ONE_SHOT_CADENCE] ?: "normal" }
    
    val defaultMonthlyCadence: Flow<String> = dataStore.data
        .map { preferences -> preferences[DEFAULT_MONTHLY_CADENCE] ?: "normal" }
    
    val defaultYearlyCadence: Flow<String> = dataStore.data
        .map { preferences -> preferences[DEFAULT_YEARLY_CADENCE] ?: "strict" }

    val customOneShotCadenceOffsets: Flow<String> = dataStore.data
        .map { preferences -> preferences[CUSTOM_ONE_SHOT_CADENCE_OFFSETS] ?: CadenceOffsetCodec.DEFAULT_ONE_SHOT }

    val customMonthlyCadenceOffsets: Flow<String> = dataStore.data
        .map { preferences -> preferences[CUSTOM_MONTHLY_CADENCE_OFFSETS] ?: CadenceOffsetCodec.DEFAULT_MONTHLY }

    val customYearlyCadenceOffsets: Flow<String> = dataStore.data
        .map { preferences -> preferences[CUSTOM_YEARLY_CADENCE_OFFSETS] ?: CadenceOffsetCodec.DEFAULT_YEARLY }
    
    // Scheduling Window
    val rollingWindowDays: Flow<Int> = dataStore.data
        .map { preferences -> preferences[ROLLING_WINDOW_DAYS] ?: 90 }
    
    // Debug Mode
    val debugMode: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[DEBUG_MODE] ?: false }
    
    // Last Audit Run
    val lastAuditRun: Flow<Long> = dataStore.data
        .map { preferences -> preferences[LAST_AUDIT_RUN] ?: 0 }
    
    // Export/Import
    val exportIncludeSettings: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[EXPORT_INCLUDE_SETTINGS] ?: true }

    // Time Format
    val use24HourFormat: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[USE_24H_FORMAT] ?: false }
    
    // Suspend functions for updates
    suspend fun setQuietHours(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        dataStore.edit { preferences ->
            preferences[QUIET_HOURS_START_HOUR] = startHour
            preferences[QUIET_HOURS_START_MINUTE] = startMinute
            preferences[QUIET_HOURS_END_HOUR] = endHour
            preferences[QUIET_HOURS_END_MINUTE] = endMinute
        }
    }

    suspend fun setQuietHoursMode(mode: QuietHoursMode) {
        dataStore.edit { preferences ->
            preferences[QUIET_HOURS_MODE] = mode.name
        }
    }
    
    suspend fun setDefaultTime(hour: Int, minute: Int) {
        dataStore.edit { preferences ->
            preferences[DEFAULT_TIME_HOUR] = hour
            preferences[DEFAULT_TIME_MINUTE] = minute
        }
    }
    
    suspend fun setDefaultCadences(oneShot: String, monthly: String, yearly: String) {
        dataStore.edit { preferences ->
            preferences[DEFAULT_ONE_SHOT_CADENCE] = oneShot
            preferences[DEFAULT_MONTHLY_CADENCE] = monthly
            preferences[DEFAULT_YEARLY_CADENCE] = yearly
        }
    }

    suspend fun setCustomCadenceOffsets(oneShot: String, monthly: String, yearly: String) {
        dataStore.edit { preferences ->
            preferences[CUSTOM_ONE_SHOT_CADENCE_OFFSETS] = oneShot
            preferences[CUSTOM_MONTHLY_CADENCE_OFFSETS] = monthly
            preferences[CUSTOM_YEARLY_CADENCE_OFFSETS] = yearly
        }
    }
    
    suspend fun setRollingWindowDays(days: Int) {
        dataStore.edit { preferences ->
            preferences[ROLLING_WINDOW_DAYS] = days
        }
    }
    
    suspend fun setDebugMode(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[DEBUG_MODE] = enabled
        }
    }
    
    suspend fun setLastAuditRun(timestamp: Long) {
        dataStore.edit { preferences ->
            preferences[LAST_AUDIT_RUN] = timestamp
        }
    }
    
    suspend fun setExportIncludeSettings(include: Boolean) {
        dataStore.edit { preferences ->
            preferences[EXPORT_INCLUDE_SETTINGS] = include
        }
    }

    suspend fun setTimeFormat(use24h: Boolean) {
        dataStore.edit { preferences ->
            preferences[USE_24H_FORMAT] = use24h
        }
    }
    
    companion object {
        private val QUIET_HOURS_START_HOUR = intPreferencesKey("quiet_hours_start_hour")
        private val QUIET_HOURS_START_MINUTE = intPreferencesKey("quiet_hours_start_minute")
        private val QUIET_HOURS_END_HOUR = intPreferencesKey("quiet_hours_end_hour")
        private val QUIET_HOURS_END_MINUTE = intPreferencesKey("quiet_hours_end_minute")
        private val QUIET_HOURS_MODE = stringPreferencesKey("quiet_hours_mode")
        
        private val DEFAULT_TIME_HOUR = intPreferencesKey("default_time_hour")
        private val DEFAULT_TIME_MINUTE = intPreferencesKey("default_time_minute")
        
        private val DEFAULT_ONE_SHOT_CADENCE = stringPreferencesKey("default_one_shot_cadence")
        private val DEFAULT_MONTHLY_CADENCE = stringPreferencesKey("default_monthly_cadence")
        private val DEFAULT_YEARLY_CADENCE = stringPreferencesKey("default_yearly_cadence")
        private val CUSTOM_ONE_SHOT_CADENCE_OFFSETS = stringPreferencesKey("custom_one_shot_cadence_offsets")
        private val CUSTOM_MONTHLY_CADENCE_OFFSETS = stringPreferencesKey("custom_monthly_cadence_offsets")
        private val CUSTOM_YEARLY_CADENCE_OFFSETS = stringPreferencesKey("custom_yearly_cadence_offsets")
        
        private val ROLLING_WINDOW_DAYS = intPreferencesKey("rolling_window_days")
        private val DEBUG_MODE = booleanPreferencesKey("debug_mode")
        private val LAST_AUDIT_RUN = longPreferencesKey("last_audit_run")
        private val EXPORT_INCLUDE_SETTINGS = booleanPreferencesKey("export_include_settings")
        private val USE_24H_FORMAT = booleanPreferencesKey("use_24h_format")
    }
}
