package com.example.tide.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(
    tableName = "checklist_items",
    foreignKeys = [
        ForeignKey(
            entity = ReminderEntity::class,
            parentColumns = ["id"],
            childColumns = ["reminderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["reminderId", "position"])
    ]
)
data class ChecklistItemEntity(
    @PrimaryKey val id: String,
    val reminderId: String,
    val title: String,
    val isDone: Boolean = false,
    val position: Int = 0,
    val createdAt: Instant,
    val updatedAt: Instant
)
