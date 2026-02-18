package com.example.tide.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.tide.data.entity.AlarmMapEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmMapDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(alarmMap: AlarmMapEntity)
    
    @Update
    suspend fun update(alarmMap: AlarmMapEntity)
    
    @Query("SELECT * FROM alarm_map WHERE instanceId = :instanceId")
    fun getByInstanceId(instanceId: String): Flow<AlarmMapEntity?>

    @Query("SELECT * FROM alarm_map WHERE instanceId = :instanceId")
    suspend fun getByInstanceIdSync(instanceId: String): AlarmMapEntity?
    
    @Query("SELECT * FROM alarm_map")
    fun getAll(): Flow<List<AlarmMapEntity>>

    @Query("SELECT * FROM alarm_map")
    suspend fun getAllSync(): List<AlarmMapEntity>
    
    @Query("DELETE FROM alarm_map WHERE instanceId = :instanceId")
    suspend fun deleteByInstanceId(instanceId: String)
    
    @Query("DELETE FROM alarm_map")
    suspend fun deleteAll()
}
