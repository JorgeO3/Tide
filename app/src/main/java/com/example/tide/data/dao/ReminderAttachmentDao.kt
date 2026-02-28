package com.example.tide.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.tide.data.entity.ReminderAttachmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderAttachmentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ReminderAttachmentEntity>)

    @Query("SELECT * FROM reminder_attachments WHERE reminderId = :reminderId ORDER BY position ASC, createdAt ASC")
    fun getByReminderId(reminderId: String): Flow<List<ReminderAttachmentEntity>>

    @Query("SELECT * FROM reminder_attachments WHERE reminderId = :reminderId ORDER BY position ASC, createdAt ASC")
    suspend fun getByReminderIdSync(reminderId: String): List<ReminderAttachmentEntity>

    @Query("SELECT * FROM reminder_attachments WHERE id = :id LIMIT 1")
    suspend fun getByIdSync(id: String): ReminderAttachmentEntity?

    @Query("DELETE FROM reminder_attachments WHERE reminderId = :reminderId")
    suspend fun deleteByReminderId(reminderId: String)

    @Query("DELETE FROM reminder_attachments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM reminder_attachments ORDER BY reminderId, position ASC")
    suspend fun getAllSync(): List<ReminderAttachmentEntity>

    @Query("DELETE FROM reminder_attachments")
    suspend fun deleteAll()
}
