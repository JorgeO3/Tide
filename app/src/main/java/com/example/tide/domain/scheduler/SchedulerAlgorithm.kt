package com.example.tide.domain.scheduler

import com.example.tide.data.entity.CadencePresetType
import com.example.tide.data.entity.InstanceKind
import com.example.tide.data.entity.InstanceStatus
import com.example.tide.data.entity.RecurrenceRule
import com.example.tide.data.entity.ScheduledInstanceEntity
import com.example.tide.data.entity.TimezonePolicy
import com.example.tide.domain.cadence.CadenceEngine
import com.example.tide.domain.recurrence.RecurrenceEngine
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.UUID

class SchedulerAlgorithm(
    private val recurrenceEngine: RecurrenceEngine,
    private val cadenceEngine: CadenceEngine
) {
    fun generateScheduledInstances(
        reminderId: String,
        startTime: Instant,
        recurrenceRule: RecurrenceRule?,
        timezonePolicy: TimezonePolicy,
        cadencePresetType: CadencePresetType,
        customOffsets: List<Long>?,
        rollingWindowDays: Int
    ): List<ScheduledInstanceEntity> {
        val now = Instant.now()
        val windowEnd = now.plus(rollingWindowDays.toLong(), ChronoUnit.DAYS)
        val instances = mutableListOf<ScheduledInstanceEntity>()
        val seenIds = mutableSetOf<String>()

        if (recurrenceRule == null) {
            val notificationTimes = cadenceEngine
                .generateNotificationTimes(startTime, cadencePresetType, customOffsets)
                .let { times ->
                    cadenceEngine.applyAntiSpamGuardrails(
                        notifications = times,
                        maxPerDay = if (cadencePresetType == CadencePresetType.STRICT) 5 else 4,
                        minIntervalHours = 2
                    )
                }
                .distinct()
                .sorted()

            notificationTimes.forEachIndexed { index, time ->
                addIfWithinWindow(
                    instances = instances,
                    seenIds = seenIds,
                    reminderId = reminderId,
                    scheduledAt = time,
                    kind = if (index == notificationTimes.lastIndex) InstanceKind.DUE else InstanceKind.PRE_ALERT,
                    windowStart = now,
                    windowEnd = windowEnd
                )
            }
            return instances
        }

        val referenceZone = when (timezonePolicy) {
            TimezonePolicy.WALL_CLOCK_LOCAL -> ZoneId.systemDefault()
            TimezonePolicy.ABSOLUTE_INSTANT -> ZoneOffset.UTC
        }

        val dueOccurrences = recurrenceEngine.generateOccurrencesInRange(
            startDate = startTime.atZone(referenceZone).toLocalDate(),
            recurrenceRule = recurrenceRule,
            timezonePolicy = timezonePolicy,
            timeOfDay = startTime.atZone(referenceZone).toLocalTime(),
            rangeStart = now,
            rangeEnd = windowEnd
        )

        dueOccurrences.forEach { occurrence ->
            val dueTime = occurrence.toInstant()
            val notificationTimes = cadenceEngine
                .generateNotificationTimes(dueTime, cadencePresetType, customOffsets)
                .let { times ->
                    cadenceEngine.applyAntiSpamGuardrails(
                        notifications = times,
                        maxPerDay = if (cadencePresetType == CadencePresetType.STRICT) 5 else 4,
                        minIntervalHours = 2
                    )
                }
                .distinct()
                .sorted()

            notificationTimes.forEachIndexed { index, time ->
                addIfWithinWindow(
                    instances = instances,
                    seenIds = seenIds,
                    reminderId = reminderId,
                    scheduledAt = time,
                    kind = if (index == notificationTimes.lastIndex) InstanceKind.DUE else InstanceKind.PRE_ALERT,
                    windowStart = now,
                    windowEnd = windowEnd
                )
            }
        }

        return instances.sortedBy { it.scheduledAt }
    }

    private fun addIfWithinWindow(
        instances: MutableList<ScheduledInstanceEntity>,
        seenIds: MutableSet<String>,
        reminderId: String,
        scheduledAt: Instant,
        kind: InstanceKind,
        windowStart: Instant,
        windowEnd: Instant
    ) {
        if (scheduledAt.isBefore(windowStart) || scheduledAt.isAfter(windowEnd)) {
            return
        }
        val instanceId = stableInstanceId(reminderId, kind, scheduledAt)
        if (!seenIds.add(instanceId)) {
            return
        }
        instances.add(
            ScheduledInstanceEntity(
                instanceId = instanceId,
                reminderId = reminderId,
                scheduledAt = scheduledAt,
                kind = kind,
                status = InstanceStatus.SCHEDULED
            )
        )
    }

    private fun stableInstanceId(
        reminderId: String,
        kind: InstanceKind,
        scheduledAt: Instant
    ): String {
        val raw = "$reminderId|${kind.name}|${scheduledAt.toEpochMilli()}"
        return UUID.nameUUIDFromBytes(raw.toByteArray(StandardCharsets.UTF_8)).toString()
    }

    fun diffScheduledInstances(
        currentInstances: List<ScheduledInstanceEntity>,
        desiredInstances: List<ScheduledInstanceEntity>
    ): SchedulerDiffResult {
        val toSchedule = desiredInstances.filter { desired ->
            currentInstances.none { it.instanceId == desired.instanceId }
        }

        val toCancel = currentInstances.filter { current ->
            desiredInstances.none { it.instanceId == current.instanceId }
        }

        val toUpdate = desiredInstances.filter { desired ->
            currentInstances.any { it.instanceId == desired.instanceId && it != desired }
        }

        return SchedulerDiffResult(toSchedule, toCancel, toUpdate)
    }
}

data class SchedulerDiffResult(
    val toSchedule: List<ScheduledInstanceEntity>,
    val toCancel: List<ScheduledInstanceEntity>,
    val toUpdate: List<ScheduledInstanceEntity>
)
