package com.example.tide.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.example.tide.data.entity.converters.ReminderTypeConverter

@Entity(tableName = "templates")
@TypeConverters(ReminderTypeConverter::class)
data class TemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val title: String,
    val notes: String?,
    val type: ReminderType,
    val category: String,
    val recurrenceRule: String?,
    val cadencePresetId: String,
    val isBuiltIn: Boolean
)
