package com.example.tide.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.tide.data.entity.EventLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EventLogDao {
    @Insert
    suspend fun insert(event: EventLogEntity)

    @Query("SELECT * FROM event_logs ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentEvents(limit: Int = 200): Flow<List<EventLogEntity>>

    @Query(
        "SELECT COUNT(*) FROM event_logs " +
            "WHERE reminderId = :reminderId " +
            "AND eventType = 'NOTIF_POSTED' " +
            "AND timestamp >= :since"
    )
    suspend fun countNotificationPostsSince(reminderId: String, since: java.time.Instant): Int

    @Query("SELECT * FROM event_logs ORDER BY timestamp DESC")
    suspend fun getAllSync(): List<EventLogEntity>

    @Query("DELETE FROM event_logs WHERE timestamp < :olderThan")
    suspend fun purgeOldEvents(olderThan: Long)

    @Query("DELETE FROM event_logs")
    suspend fun deleteAll()
}
