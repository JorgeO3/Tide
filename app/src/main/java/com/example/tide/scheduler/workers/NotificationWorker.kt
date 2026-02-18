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
import com.example.tide.scheduler.TideScheduler
import com.example.tide.scheduler.TideNotificationManager
import com.example.tide.settings.AppSettings
import com.example.tide.settings.QuietHoursMode
import com.example.tide.settings.QuietHoursPolicy
import com.example.tide.settings.dataStore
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
            val reminder = database.reminderDao().getByIdSync(reminderId) ?: return@withContext Result.failure()
            val instance = database.scheduledInstanceDao().getByInstanceIdSync(instanceId) ?: return@withContext Result.failure()
            val notificationManager = TideNotificationManager(applicationContext)
            val scheduler = TideScheduler(applicationContext)
            val now = Instant.now()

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
            val maxPerDay = if (reminder.priority == ReminderPriority.IMPORTANT) 6 else 3
            if (alreadyPostedToday >= maxPerDay) {
                database.scheduledInstanceDao().updateStatus(instanceId, InstanceStatus.CANCELED)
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
            val isQuietHours = QuietHoursPolicy.isWithinQuietHours(
                candidate = now.atZone(ZoneId.systemDefault()).toLocalTime(),
                start = quietStart,
                end = quietEnd
            )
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

            val posted = notificationManager.showNotification(
                instanceId = instanceId,
                reminderId = reminderId,
                title = reminder.title,
                content = reminder.notes ?: "Reminder due",
                priority = reminder.priority,
                category = reminder.category,
                scheduledAt = instance.scheduledAt,
                useQuietChannel = useQuietChannel
            )

            database.scheduledInstanceDao().updateStatus(instanceId, InstanceStatus.FIRED)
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
