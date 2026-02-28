package com.example.tide.scheduler.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import com.example.tide.data.TideDatabase
import com.example.tide.data.entity.EventLogEntity
import com.example.tide.data.entity.EventType
import com.example.tide.data.entity.InstanceStatus
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.scheduler.ReminderSoundPolicy
import com.example.tide.scheduler.TideScheduler
import com.example.tide.scheduler.TideNotificationManager
import com.example.tide.settings.AppSettings
import com.example.tide.settings.FocusProfile
import com.example.tide.settings.QuietHoursMode
import com.example.tide.settings.QuietHoursPolicy
import com.example.tide.settings.dataStore
import com.example.tide.util.TagCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class NotificationWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val instanceId = inputData.getString(KEY_INSTANCE_ID) ?: return@withContext Result.failure()
        val reminderId = inputData.getString(KEY_REMINDER_ID) ?: return@withContext Result.failure()

        if (instanceId.isBlank() || reminderId.isBlank()) return@withContext Result.failure()

        return@withContext try {
            val database = TideDatabase.getInstance(applicationContext)
            val appSettings = AppSettings(applicationContext.dataStore)
            val scheduler = TideScheduler(applicationContext)
            val reminder = database.reminderDao().getByIdSync(reminderId)
            val instance = database.scheduledInstanceDao().getByInstanceIdSync(instanceId)
            val now = Instant.now()
            if (reminder == null || instance == null) {
                scheduler.cancelAlarm(instanceId)
                database.alarmMapDao().deleteByInstanceId(instanceId)
                if (instance != null) {
                    database.scheduledInstanceDao().updateStatus(instanceId, InstanceStatus.CANCELED)
                }
                database.eventLogDao().insert(
                    EventLogEntity(
                        id = UUID.randomUUID().toString(),
                        timestamp = now,
                        reminderId = reminderId,
                        instanceId = instanceId,
                        eventType = EventType.CANCELED,
                        metadata = "Dropped stale alarm trigger; reminderExists=${reminder != null}, instanceExists=${instance != null}"
                    )
                )
                return@withContext Result.success()
            }
            val notificationManager = TideNotificationManager(applicationContext)

            if (instance.status != InstanceStatus.SCHEDULED) {
                return@withContext Result.success()
            }

            database.eventLogDao().insert(
                EventLogEntity(
                    id = UUID.randomUUID().toString(),
                    timestamp = now,
                    reminderId = reminderId,
                    instanceId = instanceId,
                    eventType = EventType.ALARM_FIRED,
                    metadata = "Alarm fired at ${instance.scheduledAt}"
                )
            )

            val dayStart = now
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
            val alreadyPostedToday = database.eventLogDao().countNotificationPostsSince(reminderId, dayStart)
            val maxPerDay = NotificationWorkerPolicy.maxPostsPerDay(reminder.priority)
            if (alreadyPostedToday >= maxPerDay) {
                database.scheduledInstanceDao().updateStatus(instanceId, InstanceStatus.CANCELED)
                database.alarmMapDao().deleteByInstanceId(instanceId)
                database.eventLogDao().insert(
                    EventLogEntity(
                        id = UUID.randomUUID().toString(),
                        timestamp = now,
                        reminderId = reminderId,
                        instanceId = instanceId,
                        eventType = EventType.CANCELED,
                        metadata = "Skipped by anti-spam guardrail: already posted $alreadyPostedToday/$maxPerDay today"
                    )
                )
                return@withContext Result.success()
            }

            val quietStart = appSettings.quietHoursStart.first()
            val quietEnd = appSettings.quietHoursEnd.first()
            val quietMode = appSettings.quietHoursMode.first()
            val focusProfile = appSettings.focusProfile.first()
            val focusWorkKeywords = appSettings.focusWorkKeywords.first()
                .split(',')
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .toSet()
                .ifEmpty { setOf("work", "office", "career", "project", "meeting") }
            val focusMutedTags = appSettings.focusMutedTags.first()
                .split(',')
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .toSet()
            val focusWorkAllowedTags = appSettings.focusWorkAllowedTags.first()
                .split(',')
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .toSet()
            val focusPersonalBlockedTags = appSettings.focusPersonalBlockedTags.first()
                .split(',')
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .toSet()
            val focusNightAllowImportantOnly = appSettings.focusNightAllowImportantOnly.first()
            val isQuietHours = QuietHoursPolicy.isWithinQuietHours(
                candidate = now.atZone(ZoneId.systemDefault()).toLocalTime(),
                start = quietStart,
                end = quietEnd
            )
            if (!FocusProfileNotificationPolicy.shouldPost(
                    profile = focusProfile,
                    category = reminder.category,
                    tags = TagCodec.deserialize(reminder.tags),
                    workKeywords = focusWorkKeywords,
                    mutedTags = focusMutedTags,
                    workAllowedTags = focusWorkAllowedTags,
                    personalBlockedTags = focusPersonalBlockedTags,
                    nightAllowImportantOnly = focusNightAllowImportantOnly,
                    priority = reminder.priority
                )
            ) {
                val delayedTo = now.plusSeconds(30 * 60)
                scheduler.cancelAlarm(instanceId)
                database.alarmMapDao().deleteByInstanceId(instanceId)
                val delayedInstance = instance.copy(
                    scheduledAt = delayedTo,
                    status = InstanceStatus.SCHEDULED
                )
                database.scheduledInstanceDao().update(delayedInstance)
                val delayedMap = scheduler.scheduleAlarm(delayedInstance)
                database.alarmMapDao().insert(delayedMap)
                database.eventLogDao().insert(
                    EventLogEntity(
                        id = UUID.randomUUID().toString(),
                        timestamp = Instant.now(),
                        reminderId = reminderId,
                        instanceId = instanceId,
                        eventType = EventType.SNOOZE,
                        metadata = "Suppressed by focus profile $focusProfile; delayed until $delayedTo"
                    )
                )
                return@withContext Result.success()
            }
            if (isQuietHours &&
                reminder.priority != ReminderPriority.IMPORTANT &&
                quietMode == QuietHoursMode.DELAY
            ) {
                val delayedTo = QuietHoursPolicy.nextEndTime(
                    candidate = now,
                    zoneId = ZoneId.systemDefault(),
                    start = quietStart,
                    end = quietEnd
                )
                if (delayedTo.isAfter(now)) {
                    scheduler.cancelAlarm(instanceId)
                    database.alarmMapDao().deleteByInstanceId(instanceId)
                    val delayedInstance = instance.copy(
                        scheduledAt = delayedTo,
                        status = InstanceStatus.SCHEDULED
                    )
                    database.scheduledInstanceDao().update(delayedInstance)
                    val delayedMap = scheduler.scheduleAlarm(delayedInstance)
                    database.alarmMapDao().insert(delayedMap)
                    database.eventLogDao().insert(
                        EventLogEntity(
                            id = UUID.randomUUID().toString(),
                            timestamp = Instant.now(),
                            reminderId = reminderId,
                            instanceId = instanceId,
                            eventType = EventType.SNOOZE,
                            metadata = "Delayed by quiet hours mode until $delayedTo"
                        )
                    )
                    return@withContext Result.success()
                }
            }
            val useQuietChannel = isQuietHours && reminder.priority != ReminderPriority.IMPORTANT
            val escalationLevel = NotificationWorkerPolicy.escalationLevel(
                priority = reminder.priority,
                postedCountToday = alreadyPostedToday
            )
            val resolvedSound = ReminderSoundPolicy.resolve(
                category = reminder.category,
                reminderSound = reminder.notificationSound
            )

            val posted = notificationManager.showNotification(
                instanceId = instanceId,
                reminderId = reminderId,
                title = reminder.title,
                content = reminder.notes ?: "Reminder due",
                priority = reminder.priority,
                category = reminder.category,
                scheduledAt = instance.scheduledAt,
                useQuietChannel = useQuietChannel,
                isSticky = reminder.isSticky,
                escalationLevel = escalationLevel,
                quickActionType = reminder.quickActionType,
                quickActionData = reminder.quickActionData,
                reminderSound = resolvedSound
            )

            database.scheduledInstanceDao().updateStatus(
                instanceId,
                if (posted) InstanceStatus.FIRED else InstanceStatus.CANCELED
            )
            database.alarmMapDao().deleteByInstanceId(instanceId)
            database.eventLogDao().insert(
                EventLogEntity(
                    id = UUID.randomUUID().toString(),
                    timestamp = Instant.now(),
                    reminderId = reminderId,
                    instanceId = instanceId,
                    eventType = if (posted) EventType.NOTIF_POSTED else EventType.CANCELED,
                    metadata = buildString {
                        append(if (posted) "Notification posted" else "Notification blocked")
                        append("; quietHours=")
                        append(isQuietHours)
                        append("; channel=")
                        append(if (useQuietChannel) "quiet" else reminder.priority.name.lowercase())
                        append("; sticky=")
                        append(reminder.isSticky)
                        append("; escalation=")
                        append(escalationLevel)
                    }
                )
            )

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val KEY_INSTANCE_ID = "instanceId"
        private const val KEY_REMINDER_ID = "reminderId"

        fun createRequest(instanceId: String, reminderId: String): OneTimeWorkRequest {
            val input = Data.Builder()
                .putString(KEY_INSTANCE_ID, instanceId)
                .putString(KEY_REMINDER_ID, reminderId)
                .build()

            return OneTimeWorkRequestBuilder<NotificationWorker>()
                .setInputData(input)
                .build()
        }
    }
}

internal object NotificationWorkerPolicy {
    fun maxPostsPerDay(priority: ReminderPriority): Int {
        return if (priority == ReminderPriority.IMPORTANT) 6 else 3
    }

    fun escalationLevel(priority: ReminderPriority, postedCountToday: Int): Int {
        if (priority != ReminderPriority.IMPORTANT) {
            return 0
        }
        return postedCountToday.coerceAtLeast(0)
    }
}
