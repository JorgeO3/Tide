package com.example.tide.scheduler.workers

import android.content.Context
import androidx.room.withTransaction
import androidx.work.CoroutineWorker
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkerParameters
import com.example.tide.data.entity.AlarmMapEntity
import com.example.tide.data.TideDatabase
import com.example.tide.data.entity.EventLogEntity
import com.example.tide.data.entity.EventType
import com.example.tide.data.entity.ScheduledInstanceEntity
import com.example.tide.domain.scheduler.SchedulerAlgorithm
import com.example.tide.scheduler.TideScheduler
import com.example.tide.settings.AppSettings
import com.example.tide.settings.ReliabilitySettings
import com.example.tide.settings.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.temporal.ChronoUnit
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
            val previousAlarmInstanceIds = database.alarmMapDao().getAllSync().map { it.instanceId }
            val previousInstancesById = database.scheduledInstanceDao().getAllSync().associateBy { it.instanceId }

            // Rebuild from scratch
            val reminders = database.reminderDao().getAllRemindersSync()
            val rollingWindowDays = appSettings.rollingWindowDays.first()
            val cadenceSettings = loadCadenceSettings(appSettings)
            val schedulesByReminderId = database.scheduleDao()
                .getAllSync()
                .associateBy { it.reminderId }
            val rebuiltInstances = mutableListOf<ScheduledInstanceEntity>()

            reminders.forEach { reminder ->
                val schedule = schedulesByReminderId[reminder.id]

                if (reminder.enabled) {
                    val cadence = resolveCadence(
                        settings = cadenceSettings,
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
                    rebuiltInstances.addAll(instances)
                }
            }

            val rebuiltAlarmMaps = mutableListOf<AlarmMapEntity>()
            val rebuiltInstanceIds = mutableListOf<String>()
            try {
                rebuiltInstances.forEach { instance ->
                    rebuiltAlarmMaps.add(scheduler.scheduleAlarm(instance))
                    rebuiltInstanceIds.add(instance.instanceId)
                }
                database.withTransaction {
                    database.scheduledInstanceDao().deleteAll()
                    database.alarmMapDao().deleteAll()
                    rebuiltInstances.forEach { database.scheduledInstanceDao().insert(it) }
                    rebuiltAlarmMaps.forEach { database.alarmMapDao().insert(it) }
                }
            } catch (e: Exception) {
                AlarmRuntimeRecovery.rollbackForFullRebuildFailure(
                    newlyScheduledIds = rebuiltInstanceIds,
                    previousAlarmInstanceIds = previousAlarmInstanceIds,
                    previousInstancesById = previousInstancesById,
                    cancelAlarm = scheduler::cancelAlarm,
                    scheduleAlarm = scheduler::scheduleAlarm
                )
                throw e
            }
            val rebuiltIdSet = rebuiltInstanceIds.toSet()
            previousAlarmInstanceIds
                .asSequence()
                .filterNot { it in rebuiltIdSet }
                .forEach { instanceId ->
                    runCatching { scheduler.cancelAlarm(instanceId) }
                }

            val now = Instant.now()
            appSettings.setLastAuditRun(now.toEpochMilli())
            reliabilitySettings.setLastFullRebuild(now.toEpochMilli())
            database.eventLogDao().purgeOldEvents(now.minus(120, ChronoUnit.DAYS).toEpochMilli())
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
