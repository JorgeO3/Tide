package com.example.tide.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.tide.data.entity.InstanceStatus
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.ScheduledInstanceEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant

data class UpcomingScheduledReminderRow(
    val instanceId: String,
    val reminderId: String,
    val scheduledAt: Instant,
    val reminderTitle: String,
    val reminderCategory: String,
    val reminderPriority: ReminderPriority
)

data class CalendarScheduledRow(
    val instanceId: String,
    val reminderId: String,
    val scheduledAt: Instant,
    val reminderTitle: String,
    val reminderCategory: String,
    val status: InstanceStatus
)

@Dao
interface ScheduledInstanceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(instance: ScheduledInstanceEntity)
    
    @Update
    suspend fun update(instance: ScheduledInstanceEntity)
    
    @Query("SELECT * FROM scheduled_instances WHERE reminderId = :reminderId ORDER BY scheduledAt ASC")
    fun getByReminderId(reminderId: String): Flow<List<ScheduledInstanceEntity>>

    @Query("SELECT * FROM scheduled_instances WHERE reminderId = :reminderId ORDER BY scheduledAt ASC")
    suspend fun getByReminderIdSync(reminderId: String): List<ScheduledInstanceEntity>
    
    @Query("SELECT * FROM scheduled_instances WHERE status = 'SCHEDULED' AND scheduledAt <= :endTime ORDER BY scheduledAt ASC")
    fun getScheduledUpTo(endTime: Instant): Flow<List<ScheduledInstanceEntity>>

    @Query("SELECT * FROM scheduled_instances WHERE status = 'SCHEDULED' AND scheduledAt <= :endTime ORDER BY scheduledAt ASC")
    suspend fun getScheduledUpToSync(endTime: Instant): List<ScheduledInstanceEntity>

    
    @Query("SELECT * FROM scheduled_instances WHERE instanceId = :instanceId")
    fun getByInstanceId(instanceId: String): Flow<ScheduledInstanceEntity?>

    @Query("SELECT * FROM scheduled_instances WHERE instanceId = :instanceId")
    suspend fun getByInstanceIdSync(instanceId: String): ScheduledInstanceEntity?

    @Query("SELECT * FROM scheduled_instances WHERE status = 'SCHEDULED' ORDER BY scheduledAt ASC LIMIT :limit")
    fun getUpcomingScheduled(limit: Int): Flow<List<ScheduledInstanceEntity>>

    @Query("SELECT * FROM scheduled_instances WHERE status = 'SCHEDULED' ORDER BY scheduledAt ASC LIMIT :limit")
    suspend fun getUpcomingScheduledSync(limit: Int): List<ScheduledInstanceEntity>

    @Query(
        """
        SELECT
            si.instanceId AS instanceId,
            si.reminderId AS reminderId,
            si.scheduledAt AS scheduledAt,
            r.title AS reminderTitle,
            r.category AS reminderCategory,
            si.status AS status
        FROM scheduled_instances si
        INNER JOIN reminders r ON r.id = si.reminderId
        WHERE r.archived = 0
            AND si.scheduledAt >= :start
            AND si.scheduledAt < :end
        ORDER BY si.scheduledAt ASC
        """
    )
    fun getCalendarItemsInRange(start: Instant, end: Instant): Flow<List<CalendarScheduledRow>>

    @Query(
        """
        SELECT
            si.instanceId AS instanceId,
            si.reminderId AS reminderId,
            si.scheduledAt AS scheduledAt,
            r.title AS reminderTitle,
            r.category AS reminderCategory,
            r.priority AS reminderPriority
        FROM scheduled_instances si
        INNER JOIN reminders r ON r.id = si.reminderId
        WHERE si.status = 'SCHEDULED' AND r.archived = 0
        ORDER BY si.scheduledAt ASC
        LIMIT :limit
        """
    )
    suspend fun getUpcomingScheduledWithReminderTitleSync(limit: Int): List<UpcomingScheduledReminderRow>

    @Query("SELECT * FROM scheduled_instances")
    suspend fun getAllSync(): List<ScheduledInstanceEntity>
    
    @Query("UPDATE scheduled_instances SET status = :status WHERE instanceId = :instanceId")
    suspend fun updateStatus(instanceId: String, status: InstanceStatus)
    
    @Query("DELETE FROM scheduled_instances WHERE reminderId = :reminderId")
    suspend fun deleteByReminderId(reminderId: String)

    @Query("DELETE FROM scheduled_instances WHERE instanceId = :instanceId")
    suspend fun deleteByInstanceId(instanceId: String)

    @Query("DELETE FROM scheduled_instances")
    suspend fun deleteAll()
}
