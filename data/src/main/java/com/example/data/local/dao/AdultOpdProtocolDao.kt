package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.AdultOpdProtocolEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AdultOpdProtocolDao {

    @Query("SELECT COUNT(*) FROM adult_opd_protocols")
    suspend fun countAll(): Int

    @Query("SELECT * FROM adult_opd_protocols ORDER BY id ASC LIMIT :limit")
    fun observeAll(limit: Int = 200): Flow<List<AdultOpdProtocolEntity>>

    @Query("SELECT * FROM adult_opd_protocols ORDER BY id ASC LIMIT :limit")
    suspend fun getAllSnapshot(limit: Int = 200): List<AdultOpdProtocolEntity>

    @Query("SELECT * FROM adult_opd_protocols WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AdultOpdProtocolEntity?

    @Query(
        """
        SELECT p.*
        FROM adult_opd_protocols p
        INNER JOIN adult_opd_protocols_fts f ON p.id = f.rowid
        WHERE adult_opd_protocols_fts MATCH :ftsQuery
        ORDER BY
            CASE
                WHEN p.diagnosis_name LIKE :rawQuery || '%' COLLATE NOCASE THEN 0
                WHEN p.icd10_code LIKE :rawQuery || '%' COLLATE NOCASE THEN 1
                ELSE 2
            END,
            p.use_count DESC,
            p.id ASC
        LIMIT :limit
        """
    )
    suspend fun searchFts(
        ftsQuery: String,
        rawQuery: String,
        limit: Int = 100
    ): List<AdultOpdProtocolEntity>

    @Query(
        """
        SELECT * FROM adult_opd_protocols
        WHERE diagnosis_name LIKE '%' || :query || '%' COLLATE NOCASE
           OR icd10_code LIKE '%' || :query || '%' COLLATE NOCASE
           OR aliases_csv LIKE '%' || :query || '%' COLLATE NOCASE
           OR presenting_symptoms LIKE '%' || :query || '%' COLLATE NOCASE
           OR specialty LIKE '%' || :query || '%' COLLATE NOCASE
           OR case_category LIKE '%' || :query || '%' COLLATE NOCASE
        ORDER BY use_count DESC, id ASC
        LIMIT :limit
        """
    )
    suspend fun searchSubstringFallback(
        query: String,
        limit: Int = 100
    ): List<AdultOpdProtocolEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<AdultOpdProtocolEntity>)

    @Query("DELETE FROM adult_opd_protocols")
    suspend fun clearAll()
}
