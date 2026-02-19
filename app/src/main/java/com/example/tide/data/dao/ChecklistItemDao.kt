package com.example.tide.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.tide.data.entity.ChecklistItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChecklistItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ChecklistItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ChecklistItemEntity>)

    @Update
    suspend fun update(item: ChecklistItemEntity)

    @Query("SELECT * FROM checklist_items WHERE reminderId = :reminderId ORDER BY position ASC, createdAt ASC")
    fun getByReminderId(reminderId: String): Flow<List<ChecklistItemEntity>>

    @Query("SELECT * FROM checklist_items WHERE reminderId = :reminderId ORDER BY position ASC, createdAt ASC")
    suspend fun getByReminderIdSync(reminderId: String): List<ChecklistItemEntity>

    @Query("SELECT * FROM checklist_items WHERE id = :id LIMIT 1")
    suspend fun getByIdSync(id: String): ChecklistItemEntity?

    @Query("SELECT * FROM checklist_items ORDER BY reminderId, position ASC")
    suspend fun getAllSync(): List<ChecklistItemEntity>

    @Query("DELETE FROM checklist_items WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM checklist_items WHERE reminderId = :reminderId")
    suspend fun deleteByReminderId(reminderId: String)

    @Query("DELETE FROM checklist_items")
    suspend fun deleteAll()
}
