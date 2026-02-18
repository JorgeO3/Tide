package com.example.tide.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ReliabilitySettings(private val dataStore: DataStore<Preferences>) {
    // Exact Alarm Capability
    val canScheduleExactAlarms: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[CAN_SCHEDULE_EXACT_ALARMS] ?: false }
    
    // Notification Permission
    val notificationsEnabled: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[NOTIFICATIONS_ENABLED] ?: false }
    
    // Force Stop Detection
    val wasForceStopped: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[WAS_FORCE_STOPPED] ?: false }
    
    // Last Full Rebuild
    val lastFullRebuild: Flow<Long> = dataStore.data
        .map { preferences -> preferences[LAST_FULL_REBUILD] ?: 0L }

    // Last app launch timestamp (best-effort force-stop signal)
    val lastAppLaunch: Flow<Long> = dataStore.data
        .map { preferences -> preferences[LAST_APP_LAUNCH] ?: 0L }
    
    // Suspend functions for updates
    suspend fun setCanScheduleExactAlarms(canSchedule: Boolean) {
        dataStore.edit { preferences ->
            preferences[CAN_SCHEDULE_EXACT_ALARMS] = canSchedule
        }
    }
    
    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[NOTIFICATIONS_ENABLED] = enabled
        }
    }
    
    suspend fun setWasForceStopped(forceStopped: Boolean) {
        dataStore.edit { preferences ->
            preferences[WAS_FORCE_STOPPED] = forceStopped
        }
    }
    
    suspend fun setLastFullRebuild(timestamp: Long) {
        dataStore.edit { preferences ->
            preferences[LAST_FULL_REBUILD] = timestamp
        }
    }

    suspend fun setLastAppLaunch(timestamp: Long) {
        dataStore.edit { preferences ->
            preferences[LAST_APP_LAUNCH] = timestamp
        }
    }
    
    companion object {
        private val CAN_SCHEDULE_EXACT_ALARMS = booleanPreferencesKey("can_schedule_exact_alarms")
        private val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val WAS_FORCE_STOPPED = booleanPreferencesKey("was_force_stopped")
        private val LAST_FULL_REBUILD = longPreferencesKey("last_full_rebuild")
        private val LAST_APP_LAUNCH = longPreferencesKey("last_app_launch")
    }
}
