package com.example.tide.data.seed

import com.example.tide.data.TideDatabase
import com.example.tide.data.entity.CadencePresetEntity
import com.example.tide.data.entity.CadencePresetType
import com.example.tide.data.entity.RecurrenceRule
import com.example.tide.data.entity.RecurrenceUnit
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.TemplateEntity
import com.example.tide.data.entity.converters.RecurrenceRuleConverter
import java.time.temporal.ChronoUnit

object DefaultDataSeeder {

    suspend fun seedIfNeeded(database: TideDatabase) {
        seedCadencePresets(database)
        seedTemplates(database)
    }

    private suspend fun seedCadencePresets(database: TideDatabase) {
        if (database.cadencePresetDao().getAllSync().isNotEmpty()) return

        val gentle = CadencePresetEntity(
            id = "preset_gentle",
            name = "Gentle",
            presetType = CadencePresetType.GENTLE,
            offsets = listOf(
                ChronoUnit.DAYS.duration.multipliedBy(-30).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-7).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-1).toMillis()
            ),
            isDefault = false
        )
        val normal = CadencePresetEntity(
            id = "preset_normal",
            name = "Normal",
            presetType = CadencePresetType.NORMAL,
            offsets = listOf(
                ChronoUnit.DAYS.duration.multipliedBy(-7).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-3).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-1).toMillis()
            ),
            isDefault = true
        )
        val strict = CadencePresetEntity(
            id = "preset_strict",
            name = "Strict",
            presetType = CadencePresetType.STRICT,
            offsets = listOf(
                ChronoUnit.DAYS.duration.multipliedBy(-30).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-14).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-7).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-3).toMillis(),
                ChronoUnit.DAYS.duration.multipliedBy(-1).toMillis(),
                ChronoUnit.HOURS.duration.multipliedBy(-12).toMillis(),
                ChronoUnit.HOURS.duration.multipliedBy(-1).toMillis()
            ),
            isDefault = false
        )

        database.cadencePresetDao().insert(gentle)
        database.cadencePresetDao().insert(normal)
        database.cadencePresetDao().insert(strict)
    }

    private suspend fun seedTemplates(database: TideDatabase) {
        if (database.templateDao().getAllTemplatesSync().any { it.isBuiltIn }) return

        val recurrenceRuleConverter = RecurrenceRuleConverter()
        val builtIns = listOf(
            TemplateEntity(
                id = "template_pay_bills",
                name = "Pay Bills",
                title = "Pay Bills",
                notes = "Monthly bills reminder",
                type = ReminderType.RECURRING,
                category = "Bills",
                recurrenceRule = recurrenceRuleConverter.fromRecurrenceRule(
                    RecurrenceRule(
                        interval = 1,
                        unit = RecurrenceUnit.MONTHLY,
                        byDay = null,
                        dayOfMonth = 1,
                        monthOfYear = null,
                        endDate = null
                    )
                ),
                cadencePresetId = "preset_normal",
                isBuiltIn = true
            ),
            TemplateEntity(
                id = "template_car_maintenance_6m",
                name = "Car Maintenance (6 months)",
                title = "Car Maintenance",
                notes = "Maintenance every 6 months",
                type = ReminderType.RECURRING,
                category = "Car",
                recurrenceRule = recurrenceRuleConverter.fromRecurrenceRule(
                    RecurrenceRule(
                        interval = 6,
                        unit = RecurrenceUnit.MONTHLY,
                        byDay = null,
                        dayOfMonth = null,
                        monthOfYear = null,
                        endDate = null
                    )
                ),
                cadencePresetId = "preset_normal",
                isBuiltIn = true
            ),
            TemplateEntity(
                id = "template_car_taxes_yearly",
                name = "Car Taxes (Yearly)",
                title = "Car Taxes",
                notes = "Yearly car taxes",
                type = ReminderType.RECURRING,
                category = "Car",
                recurrenceRule = recurrenceRuleConverter.fromRecurrenceRule(
                    RecurrenceRule(
                        interval = 1,
                        unit = RecurrenceUnit.YEARLY,
                        byDay = null,
                        dayOfMonth = 15,
                        monthOfYear = 4,
                        endDate = null
                    )
                ),
                cadencePresetId = "preset_strict",
                isBuiltIn = true
            ),
            TemplateEntity(
                id = "template_monthiversary",
                name = "Monthiversary",
                title = "Monthiversary",
                notes = "Monthly relationship reminder",
                type = ReminderType.RECURRING,
                category = "Relationship",
                recurrenceRule = recurrenceRuleConverter.fromRecurrenceRule(
                    RecurrenceRule(
                        interval = 1,
                        unit = RecurrenceUnit.MONTHLY,
                        byDay = null,
                        dayOfMonth = null,
                        monthOfYear = null,
                        endDate = null
                    )
                ),
                cadencePresetId = "preset_gentle",
                isBuiltIn = true
            ),
            TemplateEntity(
                id = "template_anniversary",
                name = "Anniversary",
                title = "Anniversary",
                notes = "Yearly anniversary reminder",
                type = ReminderType.RECURRING,
                category = "Relationship",
                recurrenceRule = recurrenceRuleConverter.fromRecurrenceRule(
                    RecurrenceRule(
                        interval = 1,
                        unit = RecurrenceUnit.YEARLY,
                        byDay = null,
                        dayOfMonth = 15,
                        monthOfYear = 6,
                        endDate = null
                    )
                ),
                cadencePresetId = "preset_strict",
                isBuiltIn = true
            )
        )

        builtIns.forEach { database.templateDao().insert(it) }
    }
}
