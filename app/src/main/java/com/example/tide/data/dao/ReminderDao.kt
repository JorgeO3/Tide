package com.example.tide.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.tide.data.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity)
    
    @Update
    suspend fun update(reminder: ReminderEntity)
    
    @Query("SELECT * FROM reminders WHERE id = :id AND archived = 0")
    fun getById(id: String): Flow<ReminderEntity?>

    @Query("SELECT * FROM reminders WHERE id = :id AND archived = 0")
    suspend fun getByIdSync(id: String): ReminderEntity?
    
    @Query("SELECT * FROM reminders WHERE type = 'ONE_SHOT' AND archived = 0 ORDER BY updatedAt DESC")
    fun getOneShotReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE type = 'ONE_SHOT' ORDER BY updatedAt DESC")
    fun getOneShotRemindersIncludingArchived(): Flow<List<ReminderEntity>>
    
    @Query("SELECT * FROM reminders WHERE type = 'RECURRING' AND archived = 0 ORDER BY updatedAt DESC")
    fun getRecurringReminders(): Flow<List<ReminderEntity>>
    
    @Query("SELECT * FROM reminders WHERE archived = 0 ORDER BY updatedAt DESC")
    fun getAllReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE archived = 0")
    suspend fun getAllRemindersSync(): List<ReminderEntity>
    
    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM reminders")
    suspend fun deleteAll()
}
