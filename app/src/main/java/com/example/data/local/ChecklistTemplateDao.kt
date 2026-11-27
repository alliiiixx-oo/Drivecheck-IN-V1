package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChecklistTemplateDao {
    @Query("SELECT * FROM checklist_templates ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<ChecklistTemplateEntity>>

    @Query("SELECT * FROM checklist_templates WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ChecklistTemplateEntity?

    @Query("SELECT * FROM checklist_templates WHERE syncStatus != 'SYNCED'")
    suspend fun getUnsyncedTemplates(): List<ChecklistTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ChecklistTemplateEntity)

    @Query("UPDATE checklist_templates SET syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateSyncStatus(id: String, syncStatus: String)

    @Query("DELETE FROM checklist_templates WHERE id = :id")
    suspend fun deleteById(id: String)
}
