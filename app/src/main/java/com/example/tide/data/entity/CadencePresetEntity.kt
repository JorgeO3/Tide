package com.example.tide.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cadence_presets")
data class CadencePresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val presetType: CadencePresetType,
    val offsets: List<Long>?,
    val isDefault: Boolean
)

enum class CadencePresetType {
    GENTLE,
    NORMAL,
    STRICT,
    CUSTOM
}