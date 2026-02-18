package com.example.tide.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.tide.data.entity.CadencePresetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CadencePresetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(preset: CadencePresetEntity)
    
    @Update
    suspend fun update(preset: CadencePresetEntity)
    
    @Query("SELECT * FROM cadence_presets WHERE id = :id")
    fun getById(id: String): Flow<CadencePresetEntity?>
    
    @Query("SELECT * FROM cadence_presets WHERE isDefault = 1 LIMIT 1")
    fun getDefault(): Flow<CadencePresetEntity?>

    @Query("SELECT * FROM cadence_presets WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefaultSync(): CadencePresetEntity?
    
    @Query("SELECT * FROM cadence_presets ORDER BY name ASC")
    fun getAll(): Flow<List<CadencePresetEntity>>

    @Query("SELECT * FROM cadence_presets ORDER BY name ASC")
    suspend fun getAllSync(): List<CadencePresetEntity>
    
    @Query("DELETE FROM cadence_presets WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM cadence_presets")
    suspend fun deleteAll()
}
