package com.example.tide.scheduler.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkerParameters
import com.example.tide.data.TideDatabase
import com.example.tide.data.entity.EventLogEntity
import com.example.tide.data.entity.EventType
import com.example.tide.data.entity.InstanceStatus
import com.example.tide.data.entity.ScheduledInstanceEntity
import com.example.tide.domain.scheduler.SchedulerAlgorithm
import com.example.tide.scheduler.TideScheduler
import com.example.tide.settings.AppSettings
import com.example.tide.settings.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

class ReconciliationWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val database = TideDatabase.getInstance(applicationContext)
            val scheduler = TideScheduler(applicationContext)
            val appSettings = AppSettings(applicationContext.dataStore)
            val algorithm = SchedulerAlgorithm(
                com.example.tide.domain.recurrence.RecurrenceEngine(),
                com.example.tide.domain.cadence.CadenceEngine()
            )

            val rollingWindowDays = appSettings.rollingWindowDays.first()
            val windowEnd = Instant.now().plus(rollingWindowDays.toLong(), ChronoUnit.DAYS)
            // Get all enabled reminders
            val reminders = database.reminderDao().getAllRemindersSync()

            // Generate desired instances
            val desiredInstances = mutableListOf<ScheduledInstanceEntity>()

            reminders.forEach { reminder ->
                val schedule = database.scheduleDao().getByReminderIdSync(reminder.id)

                if (reminder.enabled) {
                    val cadence = resolveCadence(
                        appSettings = appSettings,
                        reminder = reminder,
                        schedule = schedule
                    )
                    val instances = algorithm.generateScheduledInstances(
                        reminderId = reminder.id,
                        startTime = reminder.dueAt ?: reminder.createdAt,
                        recurrenceRule = schedule?.recurrenceRule,
                        timezonePolicy = reminder.timezonePolicy,
                        cadencePresetType = cadence.presetType,
                        customOffsets = cadence.customOffsets,
                        rollingWindowDays = rollingWindowDays
                    )
                    desiredInstances.addAll(instances)
                }
            }

            // Get current instances
            val currentInstances = database.scheduledInstanceDao().getScheduledUpTo(windowEnd).first()

            // Diff and apply changes
            val diffResult = algorithm.diffScheduledInstances(currentInstances, desiredInstances)

            diffResult.toCancel.forEach { instance ->
                scheduler.cancelAlarm(instance.instanceId)
                database.scheduledInstanceDao().updateStatus(instance.instanceId, InstanceStatus.CANCELED)
                database.alarmMapDao().deleteByInstanceId(instance.instanceId)
            }

            diffResult.toSchedule.forEach { instance ->
                database.scheduledInstanceDao().insert(instance)
                val alarmMap = scheduler.scheduleAlarm(instance)
                database.alarmMapDao().insert(alarmMap)
            }

            diffResult.toUpdate.forEach { instance ->
                database.scheduledInstanceDao().update(instance)
                scheduler.cancelAlarm(instance.instanceId)
                database.alarmMapDao().deleteByInstanceId(instance.instanceId)
                val alarmMap = scheduler.scheduleAlarm(instance)
                database.alarmMapDao().insert(alarmMap)
            }

            val now = Instant.now()
            appSettings.setLastAuditRun(now.toEpochMilli())
            database.eventLogDao().insert(
                EventLogEntity(
                    id = UUID.randomUUID().toString(),
                    timestamp = now,
                    reminderId = null,
                    instanceId = null,
                    eventType = EventType.AUDIT_RUN,
                    metadata = "Reconciled: +${diffResult.toSchedule.size}, -${diffResult.toCancel.size}, ~${diffResult.toUpdate.size}"
                )
            )

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun createRequest(): androidx.work.OneTimeWorkRequest {
            return androidx.work.OneTimeWorkRequestBuilder<ReconciliationWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
        }
    }
}
