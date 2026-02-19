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

data class CadenceSettingsSnapshot(
    val defaultOneShotCadence: String,
    val defaultMonthlyCadence: String,
    val defaultYearlyCadence: String,
    val customOneShotCadenceOffsets: String,
    val customMonthlyCadenceOffsets: String,
    val customYearlyCadenceOffsets: String
)

suspend fun loadCadenceSettings(appSettings: AppSettings): CadenceSettingsSnapshot {
    return CadenceSettingsSnapshot(
        defaultOneShotCadence = appSettings.defaultOneShotCadence.first(),
        defaultMonthlyCadence = appSettings.defaultMonthlyCadence.first(),
        defaultYearlyCadence = appSettings.defaultYearlyCadence.first(),
        customOneShotCadenceOffsets = appSettings.customOneShotCadenceOffsets.first(),
        customMonthlyCadenceOffsets = appSettings.customMonthlyCadenceOffsets.first(),
        customYearlyCadenceOffsets = appSettings.customYearlyCadenceOffsets.first()
    )
}

fun resolveCadence(
    settings: CadenceSettingsSnapshot,
    reminder: ReminderEntity,
    schedule: ScheduleEntity?
): ResolvedCadence {
    val cadenceRaw = when {
        reminder.type == ReminderType.ONE_SHOT -> settings.defaultOneShotCadence
        schedule?.recurrenceRule?.unit == RecurrenceUnit.YEARLY -> settings.defaultYearlyCadence
        else -> settings.defaultMonthlyCadence
    }.trim()

    val customRaw = when {
        reminder.type == ReminderType.ONE_SHOT -> settings.customOneShotCadenceOffsets
        schedule?.recurrenceRule?.unit == RecurrenceUnit.YEARLY -> settings.customYearlyCadenceOffsets
        else -> settings.customMonthlyCadenceOffsets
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
