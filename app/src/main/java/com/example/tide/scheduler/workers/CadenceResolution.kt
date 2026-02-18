package com.example.tide.scheduler.workers

import com.example.tide.data.entity.CadencePresetType
import com.example.tide.data.entity.RecurrenceUnit
import com.example.tide.data.entity.ReminderEntity
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.ScheduleEntity
import com.example.tide.domain.cadence.CadenceOffsetCodec
import com.example.tide.settings.AppSettings
import kotlinx.coroutines.flow.first

data class ResolvedCadence(
    val presetType: CadencePresetType,
    val customOffsets: List<Long>?
)

suspend fun resolveCadence(
    appSettings: AppSettings,
    reminder: ReminderEntity,
    schedule: ScheduleEntity?
): ResolvedCadence {
    val cadenceRaw = when {
        reminder.type == ReminderType.ONE_SHOT -> appSettings.defaultOneShotCadence.first()
        schedule?.recurrenceRule?.unit == RecurrenceUnit.YEARLY -> appSettings.defaultYearlyCadence.first()
        else -> appSettings.defaultMonthlyCadence.first()
    }.trim()

    val customRaw = when {
        reminder.type == ReminderType.ONE_SHOT -> appSettings.customOneShotCadenceOffsets.first()
        schedule?.recurrenceRule?.unit == RecurrenceUnit.YEARLY -> appSettings.customYearlyCadenceOffsets.first()
        else -> appSettings.customMonthlyCadenceOffsets.first()
    }

    val presetType = when (cadenceRaw.lowercase()) {
        "gentle" -> CadencePresetType.GENTLE
        "strict" -> CadencePresetType.STRICT
        "custom" -> CadencePresetType.CUSTOM
        else -> CadencePresetType.NORMAL
    }

    val customOffsets = if (presetType == CadencePresetType.CUSTOM) {
        CadenceOffsetCodec.parse(customRaw)
    } else {
        null
    }

    return ResolvedCadence(
        presetType = presetType,
        customOffsets = customOffsets
    )
}
