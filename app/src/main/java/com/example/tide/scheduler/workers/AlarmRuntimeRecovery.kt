package com.example.tide.scheduler.workers

import com.example.tide.data.entity.ScheduledInstanceEntity

internal object AlarmRuntimeRecovery {

    fun rollbackForReconciliationFailure(
        preCommitScheduledIds: Collection<String>,
        updatedInstanceIds: Collection<String>,
        previousInstancesById: Map<String, ScheduledInstanceEntity>,
        cancelAlarm: (String) -> Unit,
        scheduleAlarm: (ScheduledInstanceEntity) -> Unit
    ) {
        preCommitScheduledIds.distinct().forEach { instanceId ->
            runCatching { cancelAlarm(instanceId) }
        }
        updatedInstanceIds.distinct().forEach { instanceId ->
            previousInstancesById[instanceId]?.let { instance ->
                runCatching { scheduleAlarm(instance) }
            }
        }
    }

    fun rollbackForFullRebuildFailure(
        newlyScheduledIds: Collection<String>,
        previousAlarmInstanceIds: Collection<String>,
        previousInstancesById: Map<String, ScheduledInstanceEntity>,
        cancelAlarm: (String) -> Unit,
        scheduleAlarm: (ScheduledInstanceEntity) -> Unit
    ) {
        newlyScheduledIds.distinct().forEach { instanceId ->
            runCatching { cancelAlarm(instanceId) }
        }
        previousAlarmInstanceIds.distinct().forEach { instanceId ->
            previousInstancesById[instanceId]?.let { instance ->
                runCatching { scheduleAlarm(instance) }
            }
        }
    }
}
