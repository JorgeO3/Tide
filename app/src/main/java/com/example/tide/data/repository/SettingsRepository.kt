package com.example.tide.data.repository

import android.content.Context
import com.example.tide.settings.AppSettings
import com.example.tide.settings.AppLanguage
import com.example.tide.settings.CategoryColorStyle
import com.example.tide.settings.FocusProfile
import com.example.tide.settings.QuietHoursMode
import com.example.tide.settings.ReliabilitySettings
import com.example.tide.settings.ThemeMode
import com.example.tide.settings.dataStore
import kotlinx.coroutines.flow.Flow
import java.time.LocalTime

class SettingsRepository(context: Context) {
    private val appSettings = AppSettings(context.dataStore)
    private val reliabilitySettings = ReliabilitySettings(context.dataStore)

    val quietHoursStart: Flow<LocalTime> = appSettings.quietHoursStart
    val quietHoursEnd: Flow<LocalTime> = appSettings.quietHoursEnd
    val quietHoursMode: Flow<QuietHoursMode> = appSettings.quietHoursMode
    val focusProfile: Flow<FocusProfile> = appSettings.focusProfile
    val defaultTimeOfDay: Flow<LocalTime> = appSettings.defaultTimeOfDay
    val defaultOneShotCadence: Flow<String> = appSettings.defaultOneShotCadence
    val defaultMonthlyCadence: Flow<String> = appSettings.defaultMonthlyCadence
    val defaultYearlyCadence: Flow<String> = appSettings.defaultYearlyCadence
    val customOneShotCadenceOffsets: Flow<String> = appSettings.customOneShotCadenceOffsets
    val customMonthlyCadenceOffsets: Flow<String> = appSettings.customMonthlyCadenceOffsets
    val customYearlyCadenceOffsets: Flow<String> = appSettings.customYearlyCadenceOffsets
    val rollingWindowDays: Flow<Int> = appSettings.rollingWindowDays
    val debugMode: Flow<Boolean> = appSettings.debugMode
    val lastAuditRun: Flow<Long> = appSettings.lastAuditRun
    val exportIncludeSettings: Flow<Boolean> = appSettings.exportIncludeSettings
    val use24HourFormat: Flow<Boolean> = appSettings.use24HourFormat
    val themeMode: Flow<ThemeMode> = appSettings.themeMode
    val useDynamicColor: Flow<Boolean> = appSettings.useDynamicColor
    val categoryColorStyle: Flow<CategoryColorStyle> = appSettings.categoryColorStyle
    val categoryColorOverrides: Flow<String> = appSettings.categoryColorOverrides
    val appLanguage: Flow<AppLanguage> = appSettings.appLanguage
    val focusWorkKeywords: Flow<String> = appSettings.focusWorkKeywords
    val focusMutedTags: Flow<String> = appSettings.focusMutedTags
    val focusWorkAllowedTags: Flow<String> = appSettings.focusWorkAllowedTags
    val focusPersonalBlockedTags: Flow<String> = appSettings.focusPersonalBlockedTags
    val focusNightAllowImportantOnly: Flow<Boolean> = appSettings.focusNightAllowImportantOnly
    val widgetMaxItems: Flow<Int> = appSettings.widgetMaxItems
    val widgetShowDoneAction: Flow<Boolean> = appSettings.widgetShowDoneAction
    val widgetShowSnoozeAction: Flow<Boolean> = appSettings.widgetShowSnoozeAction

    val canScheduleExactAlarms: Flow<Boolean> = reliabilitySettings.canScheduleExactAlarms
    val notificationsEnabled: Flow<Boolean> = reliabilitySettings.notificationsEnabled
    val wasForceStopped: Flow<Boolean> = reliabilitySettings.wasForceStopped
    val lastFullRebuild: Flow<Long> = reliabilitySettings.lastFullRebuild
    val lastAppLaunch: Flow<Long> = reliabilitySettings.lastAppLaunch

    suspend fun setDebugMode(enabled: Boolean) = appSettings.setDebugMode(enabled)
    suspend fun setLastAuditRun(timestamp: Long) = appSettings.setLastAuditRun(timestamp)
    suspend fun setRollingWindowDays(days: Int) = appSettings.setRollingWindowDays(days)
    suspend fun setQuietHoursMode(mode: QuietHoursMode) = appSettings.setQuietHoursMode(mode)
    suspend fun setFocusProfile(profile: FocusProfile) = appSettings.setFocusProfile(profile)
    suspend fun setQuietHours(start: LocalTime, end: LocalTime) =
        appSettings.setQuietHours(start.hour, start.minute, end.hour, end.minute)

    suspend fun setTimeFormat(use24h: Boolean) = appSettings.setTimeFormat(use24h)
    suspend fun setThemeMode(mode: ThemeMode) = appSettings.setThemeMode(mode)
    suspend fun setUseDynamicColor(enabled: Boolean) = appSettings.setUseDynamicColor(enabled)
    suspend fun setCategoryColorStyle(style: CategoryColorStyle) = appSettings.setCategoryColorStyle(style)
    suspend fun setCategoryColorOverrides(value: String) = appSettings.setCategoryColorOverrides(value)
    suspend fun setAppLanguage(language: AppLanguage) = appSettings.setAppLanguage(language)
    suspend fun setFocusWorkKeywords(value: String) = appSettings.setFocusWorkKeywords(value)
    suspend fun setFocusMutedTags(value: String) = appSettings.setFocusMutedTags(value)
    suspend fun setFocusWorkAllowedTags(value: String) = appSettings.setFocusWorkAllowedTags(value)
    suspend fun setFocusPersonalBlockedTags(value: String) = appSettings.setFocusPersonalBlockedTags(value)
    suspend fun setFocusNightAllowImportantOnly(enabled: Boolean) = appSettings.setFocusNightAllowImportantOnly(enabled)
    suspend fun setWidgetOptions(maxItems: Int, showDoneAction: Boolean, showSnoozeAction: Boolean) =
        appSettings.setWidgetOptions(maxItems, showDoneAction, showSnoozeAction)

    suspend fun setDefaultTimeOfDay(value: LocalTime) =
        appSettings.setDefaultTime(value.hour, value.minute)

    suspend fun setDefaultCadences(oneShot: String, monthly: String, yearly: String) =
        appSettings.setDefaultCadences(oneShot, monthly, yearly)
    suspend fun setCustomCadenceOffsets(oneShot: String, monthly: String, yearly: String) =
        appSettings.setCustomCadenceOffsets(oneShot, monthly, yearly)

    suspend fun setExportIncludeSettings(include: Boolean) = appSettings.setExportIncludeSettings(include)
    suspend fun setCanScheduleExactAlarms(enabled: Boolean) = reliabilitySettings.setCanScheduleExactAlarms(enabled)
    suspend fun setNotificationsEnabled(enabled: Boolean) = reliabilitySettings.setNotificationsEnabled(enabled)
    suspend fun setWasForceStopped(forceStopped: Boolean) = reliabilitySettings.setWasForceStopped(forceStopped)
    suspend fun setLastFullRebuild(timestamp: Long) = reliabilitySettings.setLastFullRebuild(timestamp)
    suspend fun setLastAppLaunch(timestamp: Long) = reliabilitySettings.setLastAppLaunch(timestamp)
}
