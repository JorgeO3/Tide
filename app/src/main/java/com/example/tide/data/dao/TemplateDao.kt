package com.example.tide.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.tide.data.entity.TemplateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TemplateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: TemplateEntity)
    
    @Update
    suspend fun update(template: TemplateEntity)
    
    @Query("SELECT * FROM templates WHERE id = :id")
    fun getById(id: String): Flow<TemplateEntity?>
    
    @Query("SELECT * FROM templates WHERE id = :id")
    suspend fun getByIdSync(id: String): TemplateEntity?
    
    @Query("SELECT * FROM templates WHERE isBuiltIn = 1 ORDER BY name ASC")
    fun getBuiltInTemplates(): Flow<List<TemplateEntity>>
    
    @Query("SELECT * FROM templates WHERE isBuiltIn = 0 ORDER BY name ASC")
    fun getCustomTemplates(): Flow<List<TemplateEntity>>
    
    @Query("SELECT * FROM templates ORDER BY name ASC")
    fun getAllTemplates(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM templates ORDER BY name ASC")
    suspend fun getAllTemplatesSync(): List<TemplateEntity>
    
    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM templates")
    suspend fun deleteAll()
}
