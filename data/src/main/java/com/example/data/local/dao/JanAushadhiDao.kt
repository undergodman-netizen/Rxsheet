package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.JanAushadhiEntity

@Dao
interface JanAushadhiDao {

    data class GroupSummaryTuple(
        val name: String,
        val priority: Int,
        val is_consumable: Int,
        val count: Int
    )

    @Query("SELECT COUNT(*) FROM jan_aushadhi_items")
    suspend fun countAll(): Int

    @Query(
        """
        SELECT * FROM jan_aushadhi_items
        ORDER BY is_consumable ASC, group_priority ASC, generic_name COLLATE NOCASE ASC
        """
    )
    suspend fun getAll(): List<JanAushadhiEntity>

    /**
     * [scopeMode]: 0 = medicines only, 1 = all, 2 = consumables only.
     */
    @Query(
        """
        SELECT
            therapeutic_group AS name,
            MIN(group_priority) AS priority,
            MAX(is_consumable) AS is_consumable,
            COUNT(*) AS count
        FROM jan_aushadhi_items
        WHERE (:scopeMode = 1 OR (:scopeMode = 0 AND is_consumable = 0) OR (:scopeMode = 2 AND is_consumable = 1))
        GROUP BY therapeutic_group
        ORDER BY priority ASC, name COLLATE NOCASE ASC
        """
    )
    suspend fun getGroups(scopeMode: Int): List<GroupSummaryTuple>

    @Query(
        """
        SELECT * FROM jan_aushadhi_items
        WHERE (:scopeMode = 1 OR (:scopeMode = 0 AND is_consumable = 0) OR (:scopeMode = 2 AND is_consumable = 1))
          AND (:therapeuticGroup IS NULL OR therapeutic_group = :therapeuticGroup)
        ORDER BY is_consumable ASC, group_priority ASC, generic_name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    suspend fun browse(
        scopeMode: Int,
        therapeuticGroup: String?,
        limit: Int = 500
    ): List<JanAushadhiEntity>

    @Query(
        """
        SELECT j.*
        FROM jan_aushadhi_items j
        INNER JOIN jan_aushadhi_fts f ON j.id = f.rowid
        WHERE jan_aushadhi_fts MATCH :ftsQuery
          AND (:scopeMode = 1 OR (:scopeMode = 0 AND j.is_consumable = 0) OR (:scopeMode = 2 AND j.is_consumable = 1))
          AND (:therapeuticGroup IS NULL OR j.therapeutic_group = :therapeuticGroup)
        ORDER BY
            CASE
                WHEN j.drug_code = :rawQuery THEN 0
                WHEN j.generic_name LIKE :rawQuery || '%' COLLATE NOCASE THEN 1
                ELSE 2
            END,
            j.is_consumable ASC,
            j.group_priority ASC,
            j.mrp ASC,
            j.generic_name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    suspend fun searchFts(
        ftsQuery: String,
        rawQuery: String,
        scopeMode: Int,
        therapeuticGroup: String?,
        limit: Int = 250
    ): List<JanAushadhiEntity>

    @Query("SELECT * FROM jan_aushadhi_items WHERE drug_code = :drugCode LIMIT 1")
    suspend fun findByDrugCode(drugCode: String): JanAushadhiEntity?

    @Query("SELECT * FROM jan_aushadhi_items WHERE external_id = :externalId LIMIT 1")
    suspend fun findByExternalId(externalId: String): JanAushadhiEntity?

    @Query(
        """
        SELECT * FROM jan_aushadhi_items
        WHERE canonical_salt_key = :saltKey
        ORDER BY mrp ASC, generic_name COLLATE NOCASE ASC
        LIMIT 30
        """
    )
    suspend fun findByCanonicalSaltKey(saltKey: String): List<JanAushadhiEntity>

    @Query(
        """
        SELECT j.*
        FROM jan_aushadhi_items j
        INNER JOIN jan_aushadhi_fts f ON j.id = f.rowid
        WHERE jan_aushadhi_fts MATCH :ftsQuery
        ORDER BY j.mrp ASC, j.generic_name COLLATE NOCASE ASC
        LIMIT 30
        """
    )
    suspend fun findBySaltFts(ftsQuery: String): List<JanAushadhiEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<JanAushadhiEntity>)

    @Query("DELETE FROM jan_aushadhi_items")
    suspend fun clearAll()
}
