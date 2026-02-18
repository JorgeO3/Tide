package com.example.tide.scheduler.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkerParameters
import com.example.tide.data.TideDatabase
import com.example.tide.data.entity.EventLogEntity
import com.example.tide.data.entity.EventType
import com.example.tide.domain.scheduler.SchedulerAlgorithm
import com.example.tide.scheduler.TideScheduler
import com.example.tide.settings.AppSettings
import com.example.tide.settings.ReliabilitySettings
import com.example.tide.settings.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

class FullRebuildWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val database = TideDatabase.getInstance(applicationContext)
            val scheduler = TideScheduler(applicationContext)
            val appSettings = AppSettings(applicationContext.dataStore)
            val reliabilitySettings = ReliabilitySettings(applicationContext.dataStore)
            val algorithm = SchedulerAlgorithm(
                com.example.tide.domain.recurrence.RecurrenceEngine(),
                com.example.tide.domain.cadence.CadenceEngine()
            )

            // Cancel all existing alarms
            val alarmMaps = database.alarmMapDao().getAllSync()
            alarmMaps.forEach { alarmMap ->
                scheduler.cancelAlarm(alarmMap.instanceId)
            }

            // Clear all scheduled instances
            database.scheduledInstanceDao().deleteAll()
            database.alarmMapDao().deleteAll()

            // Rebuild from scratch
            val reminders = database.reminderDao().getAllRemindersSync()
            val rollingWindowDays = appSettings.rollingWindowDays.first()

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

                    instances.forEach { instance ->
                        database.scheduledInstanceDao().insert(instance)
                        val alarmMap = scheduler.scheduleAlarm(instance)
                        database.alarmMapDao().insert(alarmMap)
                    }
                }
            }

            val now = Instant.now()
            appSettings.setLastAuditRun(now.toEpochMilli())
            reliabilitySettings.setLastFullRebuild(now.toEpochMilli())
            database.eventLogDao().insert(
                EventLogEntity(
                    id = UUID.randomUUID().toString(),
                    timestamp = now,
                    reminderId = null,
                    instanceId = null,
                    eventType = EventType.RESCHEDULE_BOOT,
                    metadata = "Full rebuild completed"
                )
            )

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun createRequest(): androidx.work.OneTimeWorkRequest {
            return androidx.work.OneTimeWorkRequestBuilder<FullRebuildWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
        }
    }
}
