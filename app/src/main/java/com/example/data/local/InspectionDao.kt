package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface InspectionDao {
    @Query("SELECT * FROM inspections ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<InspectionEntity>>

    @Query("SELECT * FROM inspections WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): InspectionEntity?

    @Query("SELECT * FROM inspections WHERE syncStatus != 'SYNCED' ORDER BY updatedAtEpochMs ASC")
    suspend fun getUnsyncedInspections(): List<InspectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: InspectionEntity)

    @Query("UPDATE inspections SET syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateSyncStatus(id: String, syncStatus: String)

    @Query("DELETE FROM inspections WHERE id = :id")
    suspend fun deleteById(id: String)
}
