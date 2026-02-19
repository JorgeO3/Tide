package com.example.tide.scheduler.workers

import android.content.Context
import androidx.room.withTransaction
import androidx.work.CoroutineWorker
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkerParameters
import com.example.tide.data.TideDatabase
import com.example.tide.data.entity.AlarmMapEntity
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
            val cadenceSettings = loadCadenceSettings(appSettings)
            val windowEnd = Instant.now().plus(rollingWindowDays.toLong(), ChronoUnit.DAYS)
            // Get all enabled reminders
            val reminders = database.reminderDao().getAllRemindersSync()
            val schedulesByReminderId = database.scheduleDao()
                .getAllSync()
                .associateBy { it.reminderId }

            // Generate desired instances
            val desiredInstances = mutableListOf<ScheduledInstanceEntity>()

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
                    desiredInstances.addAll(instances)
                }
            }

            // Get current instances
            val currentInstances = database.scheduledInstanceDao().getScheduledUpToSync(windowEnd)
            val currentInstancesById = currentInstances.associateBy { it.instanceId }

            // Diff and apply changes
            val diffResult = algorithm.diffScheduledInstances(currentInstances, desiredInstances)
            val stagedAlarmMaps = mutableMapOf<String, AlarmMapEntity>()
            val preCommitScheduledIds = mutableListOf<String>()
            val updatedInstanceIds = diffResult.toUpdate.map { it.instanceId }

            try {
                (diffResult.toSchedule + diffResult.toUpdate).forEach { instance ->
                    val alarmMap = scheduler.scheduleAlarm(instance)
                    stagedAlarmMaps[instance.instanceId] = alarmMap
                    preCommitScheduledIds.add(instance.instanceId)
                }

                database.withTransaction {
                    diffResult.toCancel.forEach { instance ->
                        database.scheduledInstanceDao().updateStatus(instance.instanceId, InstanceStatus.CANCELED)
                        database.alarmMapDao().deleteByInstanceId(instance.instanceId)
                    }

                    diffResult.toSchedule.forEach { instance ->
                        val alarmMap = requireNotNull(stagedAlarmMaps[instance.instanceId]) {
                            "Missing staged alarm map for scheduled instance ${instance.instanceId}"
                        }
                        database.scheduledInstanceDao().insert(instance)
                        database.alarmMapDao().insert(alarmMap)
                    }

                    diffResult.toUpdate.forEach { instance ->
                        val alarmMap = requireNotNull(stagedAlarmMaps[instance.instanceId]) {
                            "Missing staged alarm map for updated instance ${instance.instanceId}"
                        }
                        database.scheduledInstanceDao().update(instance)
                        database.alarmMapDao().deleteByInstanceId(instance.instanceId)
                        database.alarmMapDao().insert(alarmMap)
                    }
                }
            } catch (e: Exception) {
                AlarmRuntimeRecovery.rollbackForReconciliationFailure(
                    preCommitScheduledIds = preCommitScheduledIds,
                    updatedInstanceIds = updatedInstanceIds,
                    previousInstancesById = currentInstancesById,
                    cancelAlarm = scheduler::cancelAlarm,
                    scheduleAlarm = scheduler::scheduleAlarm
                )
                throw e
            }

            diffResult.toCancel.forEach { instance ->
                runCatching { scheduler.cancelAlarm(instance.instanceId) }
            }

            val now = Instant.now()
            appSettings.setLastAuditRun(now.toEpochMilli())
            database.eventLogDao().purgeOldEvents(now.minus(120, ChronoUnit.DAYS).toEpochMilli())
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
