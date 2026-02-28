package com.example.tide.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(
    tableName = "reminder_attachments",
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
data class ReminderAttachmentEntity(
    @PrimaryKey val id: String,
    val reminderId: String,
    val contentUri: String,
    val displayName: String,
    val mimeType: String?,
    val sizeBytes: Long?,
    val position: Int,
    val createdAt: Instant,
    val updatedAt: Instant
)
