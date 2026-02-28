package com.example.tide.data.repository

import android.content.Context
import androidx.work.WorkManager
import androidx.room.withTransaction
import com.example.tide.data.TideDatabase
import com.example.tide.data.dao.*
import com.example.tide.data.entity.CadencePresetEntity
import com.example.tide.data.entity.ChecklistItemEntity
import com.example.tide.data.entity.EventLogEntity
import com.example.tide.data.entity.ReminderAttachmentEntity
import com.example.tide.data.entity.RecurrenceRule
import com.example.tide.data.entity.RecurrenceUnit
import com.example.tide.data.entity.QuickActionType
import com.example.tide.data.entity.ReminderEntity
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.ReminderSound
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.ScheduleEntity
import com.example.tide.data.entity.ScheduledInstanceEntity
import com.example.tide.data.entity.TemplateEntity
import com.example.tide.data.entity.TimezonePolicy
import com.example.tide.scheduler.TideScheduler
import com.example.tide.scheduler.workers.ReconcileEnqueuer
import com.example.tide.settings.AppSettings
import com.example.tide.settings.dataStore
import com.example.tide.util.LocalAttachmentManager
import com.example.tide.util.TagCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class ReminderRepository(
    private val context: Context,
    private val database: TideDatabase?,
    private val reminderDao: ReminderDao,
    private val checklistItemDao: ChecklistItemDao,
    private val reminderAttachmentDao: ReminderAttachmentDao,
    private val scheduleDao: ScheduleDao,
    private val templateDao: TemplateDao,
    private val scheduledInstanceDao: ScheduledInstanceDao,
    private val cadencePresetDao: CadencePresetDao,
    private val eventLogDao: EventLogDao,
    private val workManager: WorkManager = WorkManager.getInstance(context),
    private val scheduler: TideScheduler = TideScheduler(context)
) {
    private val appSettings = AppSettings(context.dataStore)
    private val attachmentManager = LocalAttachmentManager(context)

    // Reminders
    fun reminders(): Flow<List<ReminderEntity>> = reminderDao.getAllReminders()
    fun allReminders(): Flow<List<ReminderEntity>> = reminderDao.getAllReminders()
    fun oneShotRemindersIncludingArchived(): Flow<List<ReminderEntity>> = reminderDao.getOneShotRemindersIncludingArchived()
    fun recurringReminders(): Flow<List<ReminderEntity>> = reminderDao.getRecurringReminders()
    fun reminder(reminderId: String): Flow<ReminderEntity?> = reminderDao.getById(reminderId)
    suspend fun getReminderSync(id: String): ReminderEntity? = reminderDao.getByIdSync(id)

    // Schedules
    fun allSchedules(): Flow<List<ScheduleEntity>> = scheduleDao.getAll()
    fun schedule(reminderId: String): Flow<ScheduleEntity?> = scheduleDao.getByReminderId(reminderId)
    suspend fun getScheduleSync(id: String): ScheduleEntity? = scheduleDao.getByReminderIdSync(id)

    // Checklist
    fun checklistItems(reminderId: String): Flow<List<ChecklistItemEntity>> = checklistItemDao.getByReminderId(reminderId)
    suspend fun getChecklistItemsSync(reminderId: String): List<ChecklistItemEntity> = checklistItemDao.getByReminderIdSync(reminderId)
    fun reminderAttachments(reminderId: String): Flow<List<ReminderAttachmentEntity>> = reminderAttachmentDao.getByReminderId(reminderId)
    suspend fun getReminderAttachmentsSync(reminderId: String): List<ReminderAttachmentEntity> =
        reminderAttachmentDao.getByReminderIdSync(reminderId)

    // Templates
    fun templates(): Flow<List<TemplateEntity>> = templateDao.getAllTemplates()
    fun builtInTemplates(): Flow<List<TemplateEntity>> = templateDao.getBuiltInTemplates()
    fun customTemplates(): Flow<List<TemplateEntity>> = templateDao.getCustomTemplates()
    fun template(id: String): Flow<TemplateEntity?> = templateDao.getById(id)
    suspend fun getTemplateSync(id: String): TemplateEntity? = templateDao.getByIdSync(id)

    // Instances
    fun upcomingScheduled(limit: Int = 10): Flow<List<ScheduledInstanceEntity>> = scheduledInstanceDao.getUpcomingScheduled(limit)
    fun scheduledInstancesByReminder(reminderId: String): Flow<List<ScheduledInstanceEntity>> = scheduledInstanceDao.getByReminderId(reminderId)
    fun calendarItems(start: Instant, end: Instant): Flow<List<CalendarScheduledRow>> =
        scheduledInstanceDao.getCalendarItemsInRange(start, end)

    // Presets & Events
    fun cadencePresets(): Flow<List<CadencePresetEntity>> = cadencePresetDao.getAll()
    fun recentEvents(limit: Int = 200): Flow<List<EventLogEntity>> = eventLogDao.getRecentEvents(limit)

    suspend fun deleteReminder(id: String) {
        val instanceIds = scheduledInstanceDao.getByReminderIdSync(id).map { it.instanceId }
        val attachmentsToCleanup = reminderAttachmentDao.getByReminderIdSync(id).map { it.contentUri }
        instanceIds.forEach { instanceId -> scheduler.cancelAlarm(instanceId) }
        if (database != null) {
            database.withTransaction {
                reminderDao.delete(id)
                checklistItemDao.deleteByReminderId(id)
                reminderAttachmentDao.deleteByReminderId(id)
                scheduleDao.deleteByReminderId(id)
                scheduledInstanceDao.deleteByReminderId(id)
            }
        } else {
            reminderDao.delete(id)
            checklistItemDao.deleteByReminderId(id)
            reminderAttachmentDao.deleteByReminderId(id)
            scheduleDao.deleteByReminderId(id)
            scheduledInstanceDao.deleteByReminderId(id)
        }
        attachmentsToCleanup.forEach(attachmentManager::deleteIfAppManaged)
        enqueueReconcile("tide_reconcile_after_delete")
    }

    suspend fun saveReminder(draft: ReminderDraft): String {
        val now = Instant.now()
        val reminderId = draft.id ?: UUID.randomUUID().toString()
        val existing = draft.id?.let { reminderDao.getByIdSync(it) }
        val existingAttachments = if (draft.id != null) {
            reminderAttachmentDao.getByReminderIdSync(reminderId)
        } else {
            emptyList()
        }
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
            dueAt = scheduledStartAt,
            tags = TagCodec.serialize(draft.tags),
            isSticky = draft.isSticky ?: existing?.isSticky ?: false,
            quickActionType = draft.quickActionType,
            quickActionData = draft.quickActionData?.trim()?.ifBlank { null },
            notificationSound = draft.notificationSound ?: existing?.notificationSound
        )
        val checklistItems = mapChecklistItems(reminderId = reminderId, draft = draft, existing = existing)
        val attachmentItems = mapAttachmentItems(reminderId = reminderId, draft = draft, existing = existing)
        val retainedAttachmentIds = attachmentItems.map { it.id }.toSet()
        val removedAttachmentUris = existingAttachments
            .asSequence()
            .filter { it.id !in retainedAttachmentIds }
            .map { it.contentUri }
            .toList()
        if (database != null) {
            database.withTransaction {
                reminderDao.insert(reminderEntity)
                checklistItemDao.deleteByReminderId(reminderId)
                if (checklistItems.isNotEmpty()) {
                    checklistItemDao.insertAll(checklistItems)
                }
                reminderAttachmentDao.deleteByReminderId(reminderId)
                if (attachmentItems.isNotEmpty()) {
                    reminderAttachmentDao.insertAll(attachmentItems)
                }

                if (reminderType == ReminderType.RECURRING) {
                    val recurrenceRule = draft.recurrenceRule ?: run {
                        val today = LocalDate.now()
                        RecurrenceRule(
                            interval = 1,
                            unit = RecurrenceUnit.MONTHLY,
                            byDay = null,
                            dayOfMonth = today.dayOfMonth,
                            monthOfYear = null,
                            endDate = null
                        )
                    }
                    val timeOfDay = draft.timeOfDay ?: scheduledStartAt.atZone(ZoneId.systemDefault()).toLocalTime()

                    scheduleDao.insert(
                        ScheduleEntity(
                            id = "schedule_$reminderId",
                            reminderId = reminderId,
                            recurrenceRule = recurrenceRule,
                            timeOfDay = timeOfDay,
                            allDay = false
                        )
                    )
                } else {
                    scheduleDao.deleteByReminderId(reminderId)
                }
            }
        } else {
            reminderDao.insert(reminderEntity)
            checklistItemDao.deleteByReminderId(reminderId)
            if (checklistItems.isNotEmpty()) {
                checklistItemDao.insertAll(checklistItems)
            }
            reminderAttachmentDao.deleteByReminderId(reminderId)
            if (attachmentItems.isNotEmpty()) {
                reminderAttachmentDao.insertAll(attachmentItems)
            }

            if (reminderType == ReminderType.RECURRING) {
                val recurrenceRule = draft.recurrenceRule ?: run {
                    val today = LocalDate.now()
                    RecurrenceRule(
                        interval = 1,
                        unit = RecurrenceUnit.MONTHLY,
                        byDay = null,
                        dayOfMonth = today.dayOfMonth,
                        monthOfYear = null,
                        endDate = null
                    )
                }
                val timeOfDay = draft.timeOfDay ?: scheduledStartAt.atZone(ZoneId.systemDefault()).toLocalTime()

                scheduleDao.insert(
                    ScheduleEntity(
                        id = "schedule_$reminderId",
                        reminderId = reminderId,
                        recurrenceRule = recurrenceRule,
                        timeOfDay = timeOfDay,
                        allDay = false
                    )
                )
            } else {
                scheduleDao.deleteByReminderId(reminderId)
            }
        }

        removedAttachmentUris.forEach(attachmentManager::deleteIfAppManaged)
        enqueueReconcile("tide_reconcile_after_save")
        return reminderId
    }

    suspend fun addChecklistItem(reminderId: String, title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        val now = Instant.now()
        val nextPosition = checklistItemDao.getByReminderIdSync(reminderId).size
        checklistItemDao.insert(
            ChecklistItemEntity(
                id = UUID.randomUUID().toString(),
                reminderId = reminderId,
                title = trimmed,
                isDone = false,
                position = nextPosition,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun toggleChecklistItem(itemId: String, isDone: Boolean) {
        val existing = checklistItemDao.getByIdSync(itemId) ?: return
        checklistItemDao.update(
            existing.copy(
                isDone = isDone,
                updatedAt = Instant.now()
            )
        )
    }

    suspend fun deleteChecklistItem(itemId: String) {
        checklistItemDao.delete(itemId)
    }

    suspend fun deleteAttachment(attachmentId: String) {
        val attachment = reminderAttachmentDao.getByIdSync(attachmentId) ?: return
        reminderAttachmentDao.deleteById(attachmentId)
        attachmentManager.deleteIfAppManaged(attachment.contentUri)
    }

    suspend fun saveTemplate(template: TemplateEntity) {
        templateDao.insert(template)
    }

    suspend fun deleteTemplate(templateId: String) {
        templateDao.delete(templateId)
    }

    suspend fun setDefaultCadencePreset(presetId: String) {
        val presets = cadencePresetDao.getAllSync()
        presets.forEach { preset ->
            cadencePresetDao.update(
                preset.copy(isDefault = preset.id == presetId)
            )
        }
    }

    private fun enqueueReconcile(@Suppress("UNUSED_PARAMETER") uniqueName: String) {
        ReconcileEnqueuer.enqueue(workManager)
    }

    private fun mapChecklistItems(
        reminderId: String,
        draft: ReminderDraft,
        existing: ReminderEntity?
    ): List<ChecklistItemEntity> {
        val now = Instant.now()
        val current = draft.checklistItems.mapIndexed { index, item ->
            ChecklistItemEntity(
                id = item.id ?: UUID.randomUUID().toString(),
                reminderId = reminderId,
                title = item.title.trim(),
                isDone = item.isDone,
                position = index,
                createdAt = item.createdAt ?: existing?.createdAt ?: now,
                updatedAt = now
            )
        }.filter { it.title.isNotBlank() }
        return current
    }

    private fun mapAttachmentItems(
        reminderId: String,
        draft: ReminderDraft,
        existing: ReminderEntity?
    ): List<ReminderAttachmentEntity> {
        val now = Instant.now()
        return draft.attachments.mapIndexedNotNull { index, item ->
            val uri = item.contentUri.trim()
            if (uri.isBlank()) {
                null
            } else {
                ReminderAttachmentEntity(
                    id = item.id ?: UUID.randomUUID().toString(),
                    reminderId = reminderId,
                    contentUri = uri,
                    displayName = item.displayName.trim().ifBlank { "Attachment" },
                    mimeType = item.mimeType?.trim()?.ifBlank { null },
                    sizeBytes = item.sizeBytes,
                    position = index,
                    createdAt = item.createdAt ?: existing?.createdAt ?: now,
                    updatedAt = now
                )
            }
        }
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
    val timezonePolicy: TimezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
    val tags: List<String> = emptyList(),
    val isSticky: Boolean? = null,
    val quickActionType: QuickActionType? = null,
    val quickActionData: String? = null,
    val notificationSound: ReminderSound? = null,
    val checklistItems: List<ChecklistItemDraft> = emptyList(),
    val attachments: List<AttachmentDraft> = emptyList()
)

data class ChecklistItemDraft(
    val id: String? = null,
    val title: String,
    val isDone: Boolean = false,
    val createdAt: Instant? = null
)

data class AttachmentDraft(
    val id: String? = null,
    val contentUri: String,
    val displayName: String,
    val mimeType: String? = null,
    val sizeBytes: Long? = null,
    val createdAt: Instant? = null
)
