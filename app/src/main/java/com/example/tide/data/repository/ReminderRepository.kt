package com.example.tide.data.repository

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.example.tide.data.TideDatabase
import com.example.tide.data.entity.RecurrenceRule
import com.example.tide.data.entity.CadencePresetEntity
import com.example.tide.data.entity.ReminderEntity
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.ScheduleEntity
import com.example.tide.data.entity.TemplateEntity
import com.example.tide.data.entity.TimezonePolicy
import com.example.tide.data.entity.converters.RecurrenceRuleConverter
import com.example.tide.scheduler.workers.ReconciliationWorker
import com.example.tide.settings.AppSettings
import com.example.tide.settings.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class ReminderRepository(
    private val context: Context,
    private val database: TideDatabase
) {
    private val appSettings by lazy { AppSettings(context.dataStore) }

    fun allReminders(): Flow<List<ReminderEntity>> = database.reminderDao().getAllReminders()
    fun oneShotReminders(): Flow<List<ReminderEntity>> = database.reminderDao().getOneShotReminders()
    fun oneShotRemindersIncludingArchived(): Flow<List<ReminderEntity>> =
        database.reminderDao().getOneShotRemindersIncludingArchived()
    fun recurringReminders(): Flow<List<ReminderEntity>> = database.reminderDao().getRecurringReminders()
    fun allSchedules(): Flow<List<ScheduleEntity>> = database.scheduleDao().getAll()
    fun builtInTemplates(): Flow<List<TemplateEntity>> = database.templateDao().getBuiltInTemplates()
    fun customTemplates(): Flow<List<TemplateEntity>> = database.templateDao().getCustomTemplates()
    fun template(id: String): Flow<TemplateEntity?> = database.templateDao().getById(id)
    fun reminder(reminderId: String): Flow<ReminderEntity?> = database.reminderDao().getById(reminderId)
    fun schedule(reminderId: String): Flow<ScheduleEntity?> = database.scheduleDao().getByReminderId(reminderId)
    fun cadencePresets(): Flow<List<CadencePresetEntity>> = database.cadencePresetDao().getAll()
    fun upcomingScheduled(limit: Int): Flow<List<com.example.tide.data.entity.ScheduledInstanceEntity>> =
        database.scheduledInstanceDao().getUpcomingScheduled(limit)

    fun scheduledInstancesByReminder(reminderId: String): Flow<List<com.example.tide.data.entity.ScheduledInstanceEntity>> =
        database.scheduledInstanceDao().getByReminderId(reminderId)

    fun recentEvents(limit: Int = 200): Flow<List<com.example.tide.data.entity.EventLogEntity>> =
        database.eventLogDao().getRecentEvents(limit)

    suspend fun getReminderSync(reminderId: String): ReminderEntity? =
        database.reminderDao().getByIdSync(reminderId)

    suspend fun getScheduleSync(reminderId: String): ScheduleEntity? =
        database.scheduleDao().getByReminderIdSync(reminderId)

    suspend fun deleteReminder(reminderId: String) {
        database.reminderDao().delete(reminderId)
        enqueueReconcile("tide_reconcile_after_delete")
    }

    suspend fun saveReminder(draft: ReminderDraft): String {
        val now = Instant.now()
        val reminderId = draft.id ?: UUID.randomUUID().toString()
        val existing = draft.id?.let { database.reminderDao().getByIdSync(it) }
        val reminderType = draft.type
        val scheduledStartAt = draft.scheduledStartAt ?: existing?.dueAt ?: now
        val reminderEntity = ReminderEntity(
            id = reminderId,
            title = draft.title.trim(),
            notes = draft.notes.trim().ifBlank { null },
            type = reminderType,
            enabled = true,
            archived = false,
            category = draft.category.trim().ifBlank { "Other" },
            priority = draft.priority,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            timezonePolicy = draft.timezonePolicy,
            dueAt = scheduledStartAt
        )
        database.reminderDao().insert(reminderEntity)

        if (reminderType == ReminderType.RECURRING) {
            val recurrenceRule = draft.recurrenceRule ?: run {
                val today = LocalDate.now()
                RecurrenceRule(
                    interval = 1,
                    unit = com.example.tide.data.entity.RecurrenceUnit.MONTHLY,
                    byDay = null,
                    dayOfMonth = today.dayOfMonth,
                    monthOfYear = null,
                    endDate = null
                )
            }
            val defaultTimeOfDay = appSettings.defaultTimeOfDay.first()
            database.scheduleDao().insert(
                ScheduleEntity(
                    id = "schedule_$reminderId",
                    reminderId = reminderId,
                    recurrenceRule = recurrenceRule,
                    timeOfDay = draft.timeOfDay ?: scheduledStartAt.atZone(java.time.ZoneId.systemDefault()).toLocalTime(),
                    allDay = false
                )
            )
        } else {
            database.scheduleDao().deleteByReminderId(reminderId)
        }

        enqueueReconcile("tide_reconcile_after_save")
        return reminderId
    }

    suspend fun applyTemplate(template: TemplateEntity): String {
        val reminderId = UUID.randomUUID().toString()
        val now = Instant.now()
        val reminder = ReminderEntity(
            id = reminderId,
            title = template.title,
            notes = template.notes,
            type = template.type,
            enabled = true,
            archived = false,
            category = template.category,
            priority = ReminderPriority.NORMAL,
            createdAt = now,
            updatedAt = now,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
            dueAt = now
        )
        database.reminderDao().insert(reminder)

        if (template.type == ReminderType.RECURRING && !template.recurrenceRule.isNullOrBlank()) {
            val recurrenceRule = RecurrenceRuleConverter().toRecurrenceRule(template.recurrenceRule)
            val defaultTime = appSettings.defaultTimeOfDay.first()
            database.scheduleDao().insert(
                ScheduleEntity(
                    id = "schedule_$reminderId",
                    reminderId = reminderId,
                    recurrenceRule = recurrenceRule,
                    timeOfDay = defaultTime,
                    allDay = false
                )
            )
        }

        enqueueReconcile("tide_reconcile_after_template_apply")
        return reminderId
    }

    suspend fun markReminderArchived(reminderId: String) {
        val existing = database.reminderDao().getByIdSync(reminderId) ?: return
        database.reminderDao().insert(
            existing.copy(
                archived = true,
                updatedAt = Instant.now()
            )
        )
        enqueueReconcile("tide_reconcile_after_archive")
    }

    suspend fun saveTemplate(template: TemplateEntity) {
        database.templateDao().insert(template)
    }

    suspend fun deleteTemplate(templateId: String) {
        database.templateDao().delete(templateId)
    }

    suspend fun setDefaultCadencePreset(presetId: String) {
        val presets = database.cadencePresetDao().getAllSync()
        presets.forEach { preset ->
            database.cadencePresetDao().update(
                preset.copy(isDefault = preset.id == presetId)
            )
        }
    }

    private fun enqueueReconcile(@Suppress("UNUSED_PARAMETER") uniqueName: String) {
        // Always use the same unique name so WorkManager deduplicates concurrent
        // reconcile requests. KEEP means an already-queued reconcile is not cancelled;
        // the running worker will pick up any changes made since it started.
        WorkManager.getInstance(context).enqueueUniqueWork(
            "tide_reconcile",
            ExistingWorkPolicy.KEEP,
            ReconciliationWorker.createRequest()
        )
    }
}

data class ReminderDraft(
    val id: String? = null,
    val title: String,
    val notes: String = "",
    val category: String = "Other",
    val type: ReminderType,
    val priority: ReminderPriority,
    val recurrenceRule: RecurrenceRule? = null,
    val timeOfDay: java.time.LocalTime? = null,
    val scheduledStartAt: Instant? = null,
    val timezonePolicy: TimezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL
)
