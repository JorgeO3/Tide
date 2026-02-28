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

    val focusProfile: Flow<FocusProfile> = dataStore.data
        .map { preferences ->
            preferences[FOCUS_PROFILE]
                ?.let { runCatching { FocusProfile.valueOf(it) }.getOrNull() }
                ?: FocusProfile.ALL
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

    // Appearance
    val themeMode: Flow<ThemeMode> = dataStore.data
        .map { preferences ->
            preferences[THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM
        }

    val useDynamicColor: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[USE_DYNAMIC_COLOR] ?: true }

    val categoryColorStyle: Flow<CategoryColorStyle> = dataStore.data
        .map { preferences ->
            preferences[CATEGORY_COLOR_STYLE]
                ?.let { runCatching { CategoryColorStyle.valueOf(it) }.getOrNull() }
                ?: CategoryColorStyle.EXPRESSIVE
        }

    val categoryColorOverrides: Flow<String> = dataStore.data
        .map { preferences -> preferences[CATEGORY_COLOR_OVERRIDES] ?: "" }

    // Language
    val appLanguage: Flow<AppLanguage> = dataStore.data
        .map { preferences ->
            preferences[APP_LANGUAGE]
                ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.ENGLISH
        }

    // Focus profile customizations
    val focusWorkKeywords: Flow<String> = dataStore.data
        .map { preferences -> preferences[FOCUS_WORK_KEYWORDS] ?: "work,office,career,project,meeting" }
    val focusMutedTags: Flow<String> = dataStore.data
        .map { preferences -> preferences[FOCUS_MUTED_TAGS] ?: "" }
    val focusWorkAllowedTags: Flow<String> = dataStore.data
        .map { preferences -> preferences[FOCUS_WORK_ALLOWED_TAGS] ?: "" }
    val focusPersonalBlockedTags: Flow<String> = dataStore.data
        .map { preferences -> preferences[FOCUS_PERSONAL_BLOCKED_TAGS] ?: "" }
    val focusNightAllowImportantOnly: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[FOCUS_NIGHT_ALLOW_IMPORTANT_ONLY] ?: true }

    // Widget options
    val widgetMaxItems: Flow<Int> = dataStore.data
        .map { preferences -> (preferences[WIDGET_MAX_ITEMS] ?: 5).coerceIn(1, 8) }
    val widgetShowDoneAction: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[WIDGET_SHOW_DONE_ACTION] ?: true }
    val widgetShowSnoozeAction: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[WIDGET_SHOW_SNOOZE_ACTION] ?: true }
    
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

    suspend fun setFocusProfile(profile: FocusProfile) {
        dataStore.edit { preferences ->
            preferences[FOCUS_PROFILE] = profile.name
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

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[THEME_MODE] = mode.name
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[USE_DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setCategoryColorStyle(style: CategoryColorStyle) {
        dataStore.edit { preferences ->
            preferences[CATEGORY_COLOR_STYLE] = style.name
        }
    }

    suspend fun setCategoryColorOverrides(value: String) {
        dataStore.edit { preferences ->
            preferences[CATEGORY_COLOR_OVERRIDES] = value
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        dataStore.edit { preferences ->
            preferences[APP_LANGUAGE] = language.name
        }
    }

    suspend fun setFocusWorkKeywords(value: String) {
        dataStore.edit { preferences ->
            preferences[FOCUS_WORK_KEYWORDS] = value
        }
    }

    suspend fun setFocusMutedTags(value: String) {
        dataStore.edit { preferences ->
            preferences[FOCUS_MUTED_TAGS] = value
        }
    }

    suspend fun setFocusWorkAllowedTags(value: String) {
        dataStore.edit { preferences ->
            preferences[FOCUS_WORK_ALLOWED_TAGS] = value
        }
    }

    suspend fun setFocusPersonalBlockedTags(value: String) {
        dataStore.edit { preferences ->
            preferences[FOCUS_PERSONAL_BLOCKED_TAGS] = value
        }
    }

    suspend fun setFocusNightAllowImportantOnly(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[FOCUS_NIGHT_ALLOW_IMPORTANT_ONLY] = enabled
        }
    }

    suspend fun setWidgetOptions(maxItems: Int, showDoneAction: Boolean, showSnoozeAction: Boolean) {
        dataStore.edit { preferences ->
            preferences[WIDGET_MAX_ITEMS] = maxItems.coerceIn(1, 8)
            preferences[WIDGET_SHOW_DONE_ACTION] = showDoneAction
            preferences[WIDGET_SHOW_SNOOZE_ACTION] = showSnoozeAction
        }
    }
    
    companion object {
        private val QUIET_HOURS_START_HOUR = intPreferencesKey("quiet_hours_start_hour")
        private val QUIET_HOURS_START_MINUTE = intPreferencesKey("quiet_hours_start_minute")
        private val QUIET_HOURS_END_HOUR = intPreferencesKey("quiet_hours_end_hour")
        private val QUIET_HOURS_END_MINUTE = intPreferencesKey("quiet_hours_end_minute")
        private val QUIET_HOURS_MODE = stringPreferencesKey("quiet_hours_mode")
        private val FOCUS_PROFILE = stringPreferencesKey("focus_profile")
        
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
        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        private val CATEGORY_COLOR_STYLE = stringPreferencesKey("category_color_style")
        private val CATEGORY_COLOR_OVERRIDES = stringPreferencesKey("category_color_overrides")
        private val APP_LANGUAGE = stringPreferencesKey("app_language")
        private val FOCUS_WORK_KEYWORDS = stringPreferencesKey("focus_work_keywords")
        private val FOCUS_MUTED_TAGS = stringPreferencesKey("focus_muted_tags")
        private val FOCUS_WORK_ALLOWED_TAGS = stringPreferencesKey("focus_work_allowed_tags")
        private val FOCUS_PERSONAL_BLOCKED_TAGS = stringPreferencesKey("focus_personal_blocked_tags")
        private val FOCUS_NIGHT_ALLOW_IMPORTANT_ONLY = booleanPreferencesKey("focus_night_allow_important_only")
        private val WIDGET_MAX_ITEMS = intPreferencesKey("widget_max_items")
        private val WIDGET_SHOW_DONE_ACTION = booleanPreferencesKey("widget_show_done_action")
        private val WIDGET_SHOW_SNOOZE_ACTION = booleanPreferencesKey("widget_show_snooze_action")
    }
}
