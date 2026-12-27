package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.FinalizedPrescriptionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FinalizedPrescriptionDao {

    @Query("SELECT * FROM finalized_prescriptions ORDER BY created_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<FinalizedPrescriptionEntity>>

    @Query("SELECT * FROM finalized_prescriptions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FinalizedPrescriptionEntity?

    @Query("SELECT * FROM finalized_prescriptions ORDER BY created_at DESC")
    suspend fun getAllSnapshot(): List<FinalizedPrescriptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FinalizedPrescriptionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<FinalizedPrescriptionEntity>)

    @Query("DELETE FROM finalized_prescriptions WHERE id = :id")
    suspend fun deleteById(id: String)
}
