package com.example.tide.settings.export

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.example.tide.data.TideDatabase
import com.example.tide.data.entity.AlarmMapEntity
import com.example.tide.data.entity.AdvancedRecurrenceType
import com.example.tide.data.entity.CadencePresetEntity
import com.example.tide.data.entity.CadencePresetType
import com.example.tide.data.entity.ChecklistItemEntity
import com.example.tide.data.entity.ReminderAttachmentEntity
import com.example.tide.data.entity.DayOfWeek
import com.example.tide.data.entity.EventLogEntity
import com.example.tide.data.entity.EventType
import com.example.tide.data.entity.InstanceKind
import com.example.tide.data.entity.InstanceStatus
import com.example.tide.data.entity.QuickActionType
import com.example.tide.data.entity.RecurrenceRule
import com.example.tide.data.entity.RecurrenceUnit
import com.example.tide.data.entity.ReminderEntity
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.ReminderSound
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.ScheduleEntity
import com.example.tide.data.entity.ScheduledInstanceEntity
import com.example.tide.data.entity.TemplateEntity
import com.example.tide.data.entity.TimezonePolicy
import com.example.tide.settings.AppLanguage
import com.example.tide.settings.CategoryColorStyle
import com.example.tide.scheduler.workers.ReconciliationWorker
import com.example.tide.settings.AppSettings
import com.example.tide.settings.FocusProfile
import com.example.tide.settings.QuietHoursMode
import com.example.tide.settings.ReliabilitySettings
import com.example.tide.settings.ThemeMode
import com.example.tide.settings.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalTime

class ExportManager(private val context: Context) {

    suspend fun exportToJson(uri: String, includeSettings: Boolean, useEncryption: Boolean): Result<String> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val database = TideDatabase.getInstance(context)
                val root = JSONObject()
                    .put("version", 1)
                    .put("exportedAt", Instant.now().toEpochMilli())
                    .put("reminders", remindersToJson(database.reminderDao().getAllRemindersSync()))
                    .put("schedules", schedulesToJson(database.scheduleDao().getAllSync()))
                    .put("scheduledInstances", scheduledInstancesToJson(database.scheduledInstanceDao().getAllSync()))
                    .put("alarmMap", alarmMapsToJson(database.alarmMapDao().getAllSync()))
                    .put("checklistItems", checklistItemsToJson(database.checklistItemDao().getAllSync()))
                    .put("attachments", attachmentsToJson(database.reminderAttachmentDao().getAllSync()))
                    .put("eventLog", eventLogsToJson(database.eventLogDao().getAllSync()))
                    .put("cadencePresets", cadenceToJson(database.cadencePresetDao().getAllSync()))
                    .put("templates", templatesToJson(database.templateDao().getAllTemplatesSync()))

                if (includeSettings) {
                    root.put("settings", exportSettings())
                }
                val payload = if (useEncryption) {
                    ExportCrypto.encrypt(root.toString(2))
                } else {
                    root.toString(2)
                }

                val targetUri = uri.toUri()
                context.contentResolver.openOutputStream(targetUri)?.bufferedWriter()?.use { writer ->
                    writer.write(payload)
                } ?: error("Unable to open export destination.")

                "Export completed successfully"
            }
        }
    }

    suspend fun importFromJson(uri: String, conflictPolicy: ConflictPolicy): Result<String> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val sourceUri = uri.toUri()
                val payload = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Unable to open import source.")
                val decodedPayload = if (ExportCrypto.isEncryptedPayload(payload)) {
                    ExportCrypto.decrypt(payload)
                } else {
                    payload
                }
                val root = JSONObject(decodedPayload)
                val database = TideDatabase.getInstance(context)

                if (conflictPolicy == ConflictPolicy.REPLACE) {
                    database.alarmMapDao().deleteAll()
                    database.scheduledInstanceDao().deleteAll()
                    database.scheduleDao().deleteAll()
                    database.checklistItemDao().deleteAll()
                    database.reminderAttachmentDao().deleteAll()
                    database.reminderDao().deleteAll()
                    database.cadencePresetDao().deleteAll()
                    database.templateDao().deleteAll()
                    database.eventLogDao().deleteAll()
                }

                root.optJSONArray("cadencePresets")?.let { array ->
                    for (index in 0 until array.length()) {
                        val json = array.getJSONObject(index)
                        database.cadencePresetDao().insert(
                            CadencePresetEntity(
                                id = json.getString("id"),
                                name = json.getString("name"),
                                presetType = CadencePresetType.valueOf(json.getString("presetType")),
                                offsets = json.optJSONArray("offsets")?.toLongList(),
                                isDefault = json.optBoolean("isDefault", false)
                            )
                        )
                    }
                }

                root.optJSONArray("reminders")?.let { array ->
                    for (index in 0 until array.length()) {
                        val json = array.getJSONObject(index)
                        database.reminderDao().insert(
                            ReminderEntity(
                                id = json.getString("id"),
                                title = json.getString("title"),
                                notes = json.optString("notes").takeIf { it.isNotBlank() },
                                type = ReminderType.valueOf(json.getString("type")),
                                enabled = json.optBoolean("enabled", true),
                                archived = json.optBoolean("archived", false),
                                category = json.optString("category", "Other"),
                                priority = ReminderPriority.valueOf(json.getString("priority")),
                                createdAt = Instant.ofEpochMilli(json.getLong("createdAt")),
                                updatedAt = Instant.ofEpochMilli(json.getLong("updatedAt")),
                                timezonePolicy = TimezonePolicy.valueOf(
                                    json.optString("timezonePolicy", TimezonePolicy.WALL_CLOCK_LOCAL.name)
                                ),
                                dueAt = json.optLong("dueAt", 0L).takeIf { it > 0L }?.let { Instant.ofEpochMilli(it) },
                                tags = json.optString("tags").takeIf { it.isNotBlank() },
                                isSticky = json.optBoolean("isSticky", false),
                                quickActionType = json.optString("quickActionType").takeIf { it.isNotBlank() }?.let {
                                    runCatching { QuickActionType.valueOf(it) }.getOrNull()
                                },
                                quickActionData = json.optString("quickActionData").takeIf { it.isNotBlank() },
                                notificationSound = json.optString("notificationSound").takeIf { it.isNotBlank() }?.let {
                                    runCatching { ReminderSound.valueOf(it) }.getOrNull()
                                }
                            )
                        )
                    }
                }

                root.optJSONArray("schedules")?.let { array ->
                    for (index in 0 until array.length()) {
                        val json = array.getJSONObject(index)
                        database.scheduleDao().insert(
                            ScheduleEntity(
                                id = json.getString("id"),
                                reminderId = json.getString("reminderId"),
                                recurrenceRule = parseRecurrenceRule(json.getJSONObject("recurrenceRule")),
                                timeOfDay = LocalTime.parse(json.getString("timeOfDay")),
                                allDay = json.optBoolean("allDay", false)
                            )
                        )
                    }
                }

                root.optJSONArray("scheduledInstances")?.let { array ->
                    for (index in 0 until array.length()) {
                        val json = array.getJSONObject(index)
                        database.scheduledInstanceDao().insert(
                            ScheduledInstanceEntity(
                                instanceId = json.getString("instanceId"),
                                reminderId = json.getString("reminderId"),
                                scheduledAt = Instant.ofEpochMilli(json.getLong("scheduledAt")),
                                kind = InstanceKind.valueOf(json.getString("kind")),
                                status = InstanceStatus.valueOf(json.getString("status"))
                            )
                        )
                    }
                }

                root.optJSONArray("alarmMap")?.let { array ->
                    for (index in 0 until array.length()) {
                        val json = array.getJSONObject(index)
                        database.alarmMapDao().insert(
                            AlarmMapEntity(
                                instanceId = json.getString("instanceId"),
                                requestCode = json.getInt("requestCode"),
                                pendingIntentKey = json.getString("pendingIntentKey"),
                                scheduledAt = Instant.ofEpochMilli(json.getLong("scheduledAt"))
                            )
                        )
                    }
                }

                root.optJSONArray("eventLog")?.let { array ->
                    for (index in 0 until array.length()) {
                        val json = array.getJSONObject(index)
                        database.eventLogDao().insert(
                            EventLogEntity(
                                id = json.getString("id"),
                                timestamp = Instant.ofEpochMilli(json.getLong("timestamp")),
                                reminderId = json.optString("reminderId").takeIf { it.isNotBlank() },
                                instanceId = json.optString("instanceId").takeIf { it.isNotBlank() },
                                eventType = EventType.valueOf(json.getString("eventType")),
                                metadata = json.optString("metadata").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }

                root.optJSONArray("checklistItems")?.let { array ->
                    for (index in 0 until array.length()) {
                        val json = array.getJSONObject(index)
                        database.checklistItemDao().insert(
                            ChecklistItemEntity(
                                id = json.getString("id"),
                                reminderId = json.getString("reminderId"),
                                title = json.getString("title"),
                                isDone = json.optBoolean("isDone", false),
                                position = json.optInt("position", 0),
                                createdAt = Instant.ofEpochMilli(json.getLong("createdAt")),
                                updatedAt = Instant.ofEpochMilli(json.getLong("updatedAt"))
                            )
                        )
                    }
                }

                root.optJSONArray("attachments")?.let { array ->
                    for (index in 0 until array.length()) {
                        val json = array.getJSONObject(index)
                        database.reminderAttachmentDao().insertAll(
                            listOf(
                                ReminderAttachmentEntity(
                                    id = json.getString("id"),
                                    reminderId = json.getString("reminderId"),
                                    contentUri = json.getString("contentUri"),
                                    displayName = json.optString("displayName", "Attachment"),
                                    mimeType = json.optString("mimeType").takeIf { it.isNotBlank() },
                                    sizeBytes = json.optLong("sizeBytes", -1L).takeIf { it >= 0L },
                                    position = json.optInt("position", 0),
                                    createdAt = Instant.ofEpochMilli(json.getLong("createdAt")),
                                    updatedAt = Instant.ofEpochMilli(json.getLong("updatedAt"))
                                )
                            )
                        )
                    }
                }

                root.optJSONArray("templates")?.let { array ->
                    for (index in 0 until array.length()) {
                        val json = array.getJSONObject(index)
                        database.templateDao().insert(
                            TemplateEntity(
                                id = json.getString("id"),
                                name = json.getString("name"),
                                title = json.getString("title"),
                                notes = json.optString("notes").takeIf { it.isNotBlank() },
                                type = ReminderType.valueOf(json.getString("type")),
                                category = json.optString("category", "Other"),
                                recurrenceRule = json.optString("recurrenceRule").takeIf { it.isNotBlank() },
                                cadencePresetId = json.optString("cadencePresetId", "preset_normal"),
                                isBuiltIn = json.optBoolean("isBuiltIn", false)
                            )
                        )
                    }
                }

                root.optJSONObject("settings")?.let { importSettings(it) }

                WorkManager.getInstance(context).enqueueUniqueWork(
                    "tide_reconcile_after_import",
                    ExistingWorkPolicy.REPLACE,
                    ReconciliationWorker.createRequest()
                )

                "Import completed successfully"
            }
        }
    }

    private suspend fun exportSettings(): JSONObject {
        val appSettings = AppSettings(context.dataStore)
        val reliability = ReliabilitySettings(context.dataStore)
        return JSONObject()
            .put("quietHoursStart", appSettings.quietHoursStart.first().toString())
            .put("quietHoursEnd", appSettings.quietHoursEnd.first().toString())
            .put("quietHoursMode", appSettings.quietHoursMode.first().name)
            .put("focusProfile", appSettings.focusProfile.first().name)
            .put("defaultTimeOfDay", appSettings.defaultTimeOfDay.first().toString())
            .put("defaultOneShotCadence", appSettings.defaultOneShotCadence.first())
            .put("defaultMonthlyCadence", appSettings.defaultMonthlyCadence.first())
            .put("defaultYearlyCadence", appSettings.defaultYearlyCadence.first())
            .put("customOneShotCadenceOffsets", appSettings.customOneShotCadenceOffsets.first())
            .put("customMonthlyCadenceOffsets", appSettings.customMonthlyCadenceOffsets.first())
            .put("customYearlyCadenceOffsets", appSettings.customYearlyCadenceOffsets.first())
            .put("rollingWindowDays", appSettings.rollingWindowDays.first())
            .put("debugMode", appSettings.debugMode.first())
            .put("themeMode", appSettings.themeMode.first().name)
            .put("useDynamicColor", appSettings.useDynamicColor.first())
            .put("categoryColorStyle", appSettings.categoryColorStyle.first().name)
            .put("categoryColorOverrides", appSettings.categoryColorOverrides.first())
            .put("appLanguage", appSettings.appLanguage.first().name)
            .put("focusWorkKeywords", appSettings.focusWorkKeywords.first())
            .put("focusMutedTags", appSettings.focusMutedTags.first())
            .put("focusWorkAllowedTags", appSettings.focusWorkAllowedTags.first())
            .put("focusPersonalBlockedTags", appSettings.focusPersonalBlockedTags.first())
            .put("focusNightAllowImportantOnly", appSettings.focusNightAllowImportantOnly.first())
            .put("widgetMaxItems", appSettings.widgetMaxItems.first())
            .put("widgetShowDoneAction", appSettings.widgetShowDoneAction.first())
            .put("widgetShowSnoozeAction", appSettings.widgetShowSnoozeAction.first())
            .put("lastAuditRun", appSettings.lastAuditRun.first())
            .put("canScheduleExactAlarms", reliability.canScheduleExactAlarms.first())
            .put("notificationsEnabled", reliability.notificationsEnabled.first())
            .put("wasForceStopped", reliability.wasForceStopped.first())
            .put("lastFullRebuild", reliability.lastFullRebuild.first())
    }

    private suspend fun importSettings(json: JSONObject) {
        val appSettings = AppSettings(context.dataStore)
        val reliability = ReliabilitySettings(context.dataStore)

        val start = LocalTime.parse(json.optString("quietHoursStart", "22:00"))
        val end = LocalTime.parse(json.optString("quietHoursEnd", "08:00"))
        appSettings.setQuietHours(start.hour, start.minute, end.hour, end.minute)
        val quietMode = json.optString("quietHoursMode", QuietHoursMode.SILENT.name)
        appSettings.setQuietHoursMode(
            runCatching { QuietHoursMode.valueOf(quietMode) }.getOrDefault(QuietHoursMode.SILENT)
        )
        val focusProfile = json.optString("focusProfile", FocusProfile.ALL.name)
        appSettings.setFocusProfile(
            runCatching { FocusProfile.valueOf(focusProfile) }.getOrDefault(FocusProfile.ALL)
        )

        val defaultTime = LocalTime.parse(json.optString("defaultTimeOfDay", "09:00"))
        appSettings.setDefaultTime(defaultTime.hour, defaultTime.minute)
        appSettings.setDefaultCadences(
            json.optString("defaultOneShotCadence", "normal"),
            json.optString("defaultMonthlyCadence", "normal"),
            json.optString("defaultYearlyCadence", "strict")
        )
        appSettings.setCustomCadenceOffsets(
            json.optString("customOneShotCadenceOffsets", "-7d,-3d,-1d,0h"),
            json.optString("customMonthlyCadenceOffsets", "-7d,-3d,-1d,0h"),
            json.optString("customYearlyCadenceOffsets", "-30d,-14d,-7d,-3d,-1d,-12h,-1h,0h")
        )
        appSettings.setRollingWindowDays(json.optInt("rollingWindowDays", 90))
        appSettings.setDebugMode(json.optBoolean("debugMode", false))
        val themeMode = json.optString("themeMode", ThemeMode.SYSTEM.name)
        appSettings.setThemeMode(runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.SYSTEM))
        appSettings.setUseDynamicColor(json.optBoolean("useDynamicColor", true))
        val categoryColorStyle = json.optString("categoryColorStyle", CategoryColorStyle.EXPRESSIVE.name)
        appSettings.setCategoryColorStyle(
            runCatching { CategoryColorStyle.valueOf(categoryColorStyle) }.getOrDefault(CategoryColorStyle.EXPRESSIVE)
        )
        appSettings.setCategoryColorOverrides(json.optString("categoryColorOverrides", ""))
        val appLanguage = json.optString("appLanguage", AppLanguage.ENGLISH.name)
        appSettings.setAppLanguage(runCatching { AppLanguage.valueOf(appLanguage) }.getOrDefault(AppLanguage.ENGLISH))
        appSettings.setFocusWorkKeywords(json.optString("focusWorkKeywords", "work,office,career,project,meeting"))
        appSettings.setFocusMutedTags(json.optString("focusMutedTags", ""))
        appSettings.setFocusWorkAllowedTags(json.optString("focusWorkAllowedTags", ""))
        appSettings.setFocusPersonalBlockedTags(json.optString("focusPersonalBlockedTags", ""))
        appSettings.setFocusNightAllowImportantOnly(json.optBoolean("focusNightAllowImportantOnly", true))
        appSettings.setWidgetOptions(
            maxItems = json.optInt("widgetMaxItems", 5),
            showDoneAction = json.optBoolean("widgetShowDoneAction", true),
            showSnoozeAction = json.optBoolean("widgetShowSnoozeAction", true)
        )
        appSettings.setLastAuditRun(json.optLong("lastAuditRun", 0L))

        reliability.setCanScheduleExactAlarms(json.optBoolean("canScheduleExactAlarms", false))
        reliability.setNotificationsEnabled(json.optBoolean("notificationsEnabled", true))
        reliability.setWasForceStopped(json.optBoolean("wasForceStopped", false))
        reliability.setLastFullRebuild(json.optLong("lastFullRebuild", 0L))
    }

    private fun remindersToJson(values: List<ReminderEntity>): JSONArray {
        val array = JSONArray()
        values.forEach { reminder ->
            array.put(
                JSONObject()
                    .put("id", reminder.id)
                    .put("title", reminder.title)
                    .put("notes", reminder.notes)
                    .put("type", reminder.type.name)
                    .put("enabled", reminder.enabled)
                    .put("archived", reminder.archived)
                    .put("category", reminder.category)
                    .put("priority", reminder.priority.name)
                    .put("createdAt", reminder.createdAt.toEpochMilli())
                    .put("updatedAt", reminder.updatedAt.toEpochMilli())
                    .put("timezonePolicy", reminder.timezonePolicy.name)
                    .put("dueAt", reminder.dueAt?.toEpochMilli())
                    .put("tags", reminder.tags)
                    .put("isSticky", reminder.isSticky)
                    .put("quickActionType", reminder.quickActionType?.name)
                    .put("quickActionData", reminder.quickActionData)
                    .put("notificationSound", reminder.notificationSound?.name)
            )
        }
        return array
    }

    private fun checklistItemsToJson(values: List<ChecklistItemEntity>): JSONArray {
        val array = JSONArray()
        values.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("reminderId", item.reminderId)
                    .put("title", item.title)
                    .put("isDone", item.isDone)
                    .put("position", item.position)
                    .put("createdAt", item.createdAt.toEpochMilli())
                    .put("updatedAt", item.updatedAt.toEpochMilli())
            )
        }
        return array
    }

    private fun attachmentsToJson(values: List<ReminderAttachmentEntity>): JSONArray {
        val array = JSONArray()
        values.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("reminderId", item.reminderId)
                    .put("contentUri", item.contentUri)
                    .put("displayName", item.displayName)
                    .put("mimeType", item.mimeType)
                    .put("sizeBytes", item.sizeBytes)
                    .put("position", item.position)
                    .put("createdAt", item.createdAt.toEpochMilli())
                    .put("updatedAt", item.updatedAt.toEpochMilli())
            )
        }
        return array
    }

    private fun schedulesToJson(values: List<ScheduleEntity>): JSONArray {
        val array = JSONArray()
        values.forEach { schedule ->
            array.put(
                JSONObject()
                    .put("id", schedule.id)
                    .put("reminderId", schedule.reminderId)
                    .put("recurrenceRule", recurrenceRuleToJson(schedule.recurrenceRule))
                    .put("timeOfDay", schedule.timeOfDay.toString())
                    .put("allDay", schedule.allDay)
            )
        }
        return array
    }

    private fun scheduledInstancesToJson(values: List<ScheduledInstanceEntity>): JSONArray {
        val array = JSONArray()
        values.forEach { instance ->
            array.put(
                JSONObject()
                    .put("instanceId", instance.instanceId)
                    .put("reminderId", instance.reminderId)
                    .put("scheduledAt", instance.scheduledAt.toEpochMilli())
                    .put("kind", instance.kind.name)
                    .put("status", instance.status.name)
            )
        }
        return array
    }

    private fun alarmMapsToJson(values: List<AlarmMapEntity>): JSONArray {
        val array = JSONArray()
        values.forEach { alarm ->
            array.put(
                JSONObject()
                    .put("instanceId", alarm.instanceId)
                    .put("requestCode", alarm.requestCode)
                    .put("pendingIntentKey", alarm.pendingIntentKey)
                    .put("scheduledAt", alarm.scheduledAt.toEpochMilli())
            )
        }
        return array
    }

    private fun eventLogsToJson(values: List<EventLogEntity>): JSONArray {
        val array = JSONArray()
        values.forEach { event ->
            array.put(
                JSONObject()
                    .put("id", event.id)
                    .put("timestamp", event.timestamp.toEpochMilli())
                    .put("reminderId", event.reminderId)
                    .put("instanceId", event.instanceId)
                    .put("eventType", event.eventType.name)
                    .put("metadata", event.metadata)
            )
        }
        return array
    }

    private fun cadenceToJson(values: List<CadencePresetEntity>): JSONArray {
        val array = JSONArray()
        values.forEach { preset ->
            val offsets = JSONArray()
            preset.offsets?.forEach { offsets.put(it) }
            array.put(
                JSONObject()
                    .put("id", preset.id)
                    .put("name", preset.name)
                    .put("presetType", preset.presetType.name)
                    .put("offsets", offsets)
                    .put("isDefault", preset.isDefault)
            )
        }
        return array
    }

    private fun templatesToJson(values: List<TemplateEntity>): JSONArray {
        val array = JSONArray()
        values.forEach { template ->
            array.put(
                JSONObject()
                    .put("id", template.id)
                    .put("name", template.name)
                    .put("title", template.title)
                    .put("notes", template.notes)
                    .put("type", template.type.name)
                    .put("category", template.category)
                    .put("recurrenceRule", template.recurrenceRule)
                    .put("cadencePresetId", template.cadencePresetId)
                    .put("isBuiltIn", template.isBuiltIn)
            )
        }
        return array
    }

    private fun recurrenceRuleToJson(rule: RecurrenceRule): JSONObject {
        val byDay = JSONArray()
        rule.byDay?.forEach { byDay.put(it.name) }
        return JSONObject()
            .put("interval", rule.interval)
            .put("unit", rule.unit.name)
            .put("byDay", byDay)
            .put("dayOfMonth", rule.dayOfMonth)
            .put("monthOfYear", rule.monthOfYear)
            .put("endDate", rule.endDate)
            .put("advancedType", rule.advancedType?.name)
            .put("nthWeekday", rule.nthWeekday?.name)
            .put("nthWeek", rule.nthWeek)
    }

    private fun parseRecurrenceRule(json: JSONObject): RecurrenceRule {
        val byDay = json.optJSONArray("byDay")?.let { array ->
            buildList {
                for (index in 0 until array.length()) {
                    add(DayOfWeek.valueOf(array.getString(index)))
                }
            }.takeIf { it.isNotEmpty() }
        }
        return RecurrenceRule(
            interval = json.optInt("interval", 1),
            unit = RecurrenceUnit.valueOf(json.optString("unit", RecurrenceUnit.MONTHLY.name)),
            byDay = byDay,
            dayOfMonth = json.optInt("dayOfMonth").takeIf { it > 0 },
            monthOfYear = json.optInt("monthOfYear").takeIf { it > 0 },
            endDate = json.optString("endDate").takeIf { it.isNotBlank() },
            advancedType = json.optString("advancedType").takeIf { it.isNotBlank() }?.let {
                runCatching { AdvancedRecurrenceType.valueOf(it) }.getOrNull()
            },
            nthWeekday = json.optString("nthWeekday").takeIf { it.isNotBlank() }?.let {
                runCatching { DayOfWeek.valueOf(it) }.getOrNull()
            },
            nthWeek = json.optInt("nthWeek").takeIf { it > 0 }
        )
    }
}

private fun JSONArray.toLongList(): List<Long> {
    val values = mutableListOf<Long>()
    for (index in 0 until length()) {
        values.add(getLong(index))
    }
    return values
}

enum class ConflictPolicy {
    REPLACE,
    MERGE
}
