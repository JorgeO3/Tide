package com.example.tide.scheduler.workers

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.core.app.NotificationManagerCompat
import androidx.work.WorkManager
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import com.example.tide.data.TideDatabase
import com.example.tide.data.entity.EventLogEntity
import com.example.tide.data.entity.EventType
import com.example.tide.data.entity.InstanceKind
import com.example.tide.data.entity.InstanceStatus
import com.example.tide.data.entity.ScheduledInstanceEntity
import com.example.tide.data.entity.ReminderType
import com.example.tide.scheduler.TideScheduler
import com.example.tide.settings.AppSettings
import com.example.tide.settings.QuietHoursPolicy
import com.example.tide.settings.dataStore
import com.example.tide.widgets.TideWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

class NotificationActionWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val instanceId = inputData.getString(KEY_INSTANCE_ID) ?: return@withContext Result.failure()
        val reminderId = inputData.getString(KEY_REMINDER_ID) ?: return@withContext Result.failure()
        val action = inputData.getString(KEY_ACTION) ?: return@withContext Result.failure()

        if (instanceId.isBlank() || reminderId.isBlank() || action.isBlank()) return@withContext Result.failure()

        return@withContext try {
            val database = TideDatabase.getInstance(applicationContext)
            val scheduler = TideScheduler(applicationContext)
            val notificationManager = NotificationManagerCompat.from(applicationContext)
            val normalizedAction = action.uppercase()
            val reminder = database.reminderDao().getByIdSync(reminderId)
            val instance = database.scheduledInstanceDao().getByInstanceIdSync(instanceId)
            var shouldRefreshWidget = false

            when (normalizedAction) {
                "DONE" -> {
                    if (NotificationActionPolicy.shouldIgnoreDone(instance?.status)) {
                        notificationManager.cancel(instanceId.hashCode())
                        return@withContext Result.success()
                    }
                    database.scheduledInstanceDao().updateStatus(instanceId, InstanceStatus.DONE)
                    scheduler.cancelAlarm(instanceId)
                    database.alarmMapDao().deleteByInstanceId(instanceId)
                    notificationManager.cancel(instanceId.hashCode())
                    if (reminder?.type == ReminderType.ONE_SHOT) {
                        database.reminderDao().insert(
                            reminder.copy(
                                enabled = false,
                                archived = true,
                                updatedAt = Instant.now()
                            )
                        )
                    }
                    database.eventLogDao().insert(
                        EventLogEntity(
                            id = UUID.randomUUID().toString(),
                            timestamp = Instant.now(),
                            reminderId = reminderId,
                            instanceId = instanceId,
                            eventType = EventType.DONE,
                            metadata = "Marked as done from notification action"
                        )
                    )
                    enqueueReconcile(reminderId)
                    shouldRefreshWidget = true
                }

                "SNOOZE" -> {
                    if (NotificationActionPolicy.shouldIgnoreSnooze(instance?.status)) {
                        notificationManager.cancel(instanceId.hashCode())
                        return@withContext Result.success()
                    }
                    database.scheduledInstanceDao().updateStatus(instanceId, InstanceStatus.SNOOZED)
                    scheduler.cancelAlarm(instanceId)
                    database.alarmMapDao().deleteByInstanceId(instanceId)
                    notificationManager.cancel(instanceId.hashCode())

                    val appSettings = AppSettings(applicationContext.dataStore)
                    val quietStart = appSettings.quietHoursStart.first()
                    val quietEnd = appSettings.quietHoursEnd.first()
                    val now = Instant.now()
                    val candidateSnooze = now.plus(1, ChronoUnit.HOURS)
                    val snoozeAt = if (reminder?.priority != com.example.tide.data.entity.ReminderPriority.IMPORTANT &&
                        QuietHoursPolicy.isWithinQuietHours(
                            candidate = candidateSnooze.atZone(ZoneId.systemDefault()).toLocalTime(),
                            start = quietStart,
                            end = quietEnd
                        )
                    ) {
                        QuietHoursPolicy.nextEndTime(
                            candidate = candidateSnooze,
                            zoneId = ZoneId.systemDefault(),
                            start = quietStart,
                            end = quietEnd
                        )
                    } else {
                        candidateSnooze
                    }

                    val snoozeInstance = ScheduledInstanceEntity(
                        instanceId = NotificationActionPolicy.snoozeInstanceId(instanceId),
                        reminderId = reminderId,
                        scheduledAt = snoozeAt,
                        kind = InstanceKind.FOLLOW_UP,
                        status = InstanceStatus.SCHEDULED
                    )
                    database.scheduledInstanceDao().insert(snoozeInstance)
                    val alarmMap = scheduler.scheduleAlarm(snoozeInstance)
                    database.alarmMapDao().insert(alarmMap)
                    database.eventLogDao().insert(
                        EventLogEntity(
                            id = UUID.randomUUID().toString(),
                            timestamp = Instant.now(),
                            reminderId = reminderId,
                            instanceId = snoozeInstance.instanceId,
                            eventType = EventType.SNOOZE,
                            metadata = "Snoozed until $snoozeAt"
                        )
                    )
                    enqueueReconcile(reminderId)
                    shouldRefreshWidget = true
                }

                "OPEN" -> {
                    database.eventLogDao().insert(
                        EventLogEntity(
                            id = UUID.randomUUID().toString(),
                            timestamp = Instant.now(),
                            reminderId = reminderId,
                            instanceId = instanceId,
                            eventType = EventType.OPENED,
                            metadata = "Open action tapped"
                        )
                    )
                }

                else -> return@withContext Result.failure()
            }

            if (shouldRefreshWidget) {
                TideWidget().updateAll(applicationContext)
            }

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val KEY_INSTANCE_ID = "instanceId"
        private const val KEY_REMINDER_ID = "reminderId"
        private const val KEY_ACTION = "action"

        fun createRequest(
            instanceId: String,
            reminderId: String,
            action: String
        ): OneTimeWorkRequest {
            val input = Data.Builder()
                .putString(KEY_INSTANCE_ID, instanceId)
                .putString(KEY_REMINDER_ID, reminderId)
                .putString(KEY_ACTION, action)
                .build()

            return OneTimeWorkRequestBuilder<NotificationActionWorker>()
                .setInputData(input)
                .build()
        }
    }

    private fun enqueueReconcile(reminderId: String) {
        @Suppress("UNUSED_PARAMETER")
        val ignored = reminderId
        ReconcileEnqueuer.enqueue(WorkManager.getInstance(applicationContext))
    }
}

internal object NotificationActionPolicy {
    fun shouldIgnoreDone(status: InstanceStatus?): Boolean {
        return status == null || status == InstanceStatus.DONE || status == InstanceStatus.CANCELED
    }

    fun shouldIgnoreSnooze(status: InstanceStatus?): Boolean {
        return status == null ||
            status == InstanceStatus.DONE ||
            status == InstanceStatus.CANCELED ||
            status == InstanceStatus.SNOOZED
    }

    fun snoozeInstanceId(instanceId: String): String {
        return UUID.nameUUIDFromBytes("snooze:$instanceId".toByteArray()).toString()
    }
}
