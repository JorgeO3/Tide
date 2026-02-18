package com.example.tide.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.tide.data.entity.ScheduleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: ScheduleEntity)
    
    @Update
    suspend fun update(schedule: ScheduleEntity)
    
    @Query("SELECT * FROM schedules WHERE reminderId = :reminderId")
    fun getByReminderId(reminderId: String): Flow<ScheduleEntity?>

    @Query("SELECT * FROM schedules WHERE reminderId = :reminderId")
    suspend fun getByReminderIdSync(reminderId: String): ScheduleEntity?
    
    @Query("SELECT * FROM schedules WHERE id = :id")
    fun getById(id: String): Flow<ScheduleEntity?>

    @Query("SELECT * FROM schedules")
    fun getAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules")
    suspend fun getAllSync(): List<ScheduleEntity>
    
    @Query("DELETE FROM schedules WHERE reminderId = :reminderId")
    suspend fun deleteByReminderId(reminderId: String)

    @Query("DELETE FROM schedules")
    suspend fun deleteAll()
}
